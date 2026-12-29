
package com.showpass.service.impl;

import com.showpass.model.enums.ReservationStatus;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReservationRedisService {

    private static final String INVENTORY_KEY_PREFIX =
            "ticket:inventory:";

    private static final String RESERVATION_KEY_PREFIX =
            "reservation:";

    private static final String EXPIRY_KEY =
            "reservation:expiry";

    public static final long HOLD_DURATION_SECONDS = 600;

    private final StringRedisTemplate redisTemplate;

    private final DefaultRedisScript<Long> reserveScript;
    private final DefaultRedisScript<Long> expireScript;

    public ReservationRedisService(
            StringRedisTemplate redisTemplate) {

        this.redisTemplate = redisTemplate;

        this.reserveScript = new DefaultRedisScript<>();

        this.reserveScript.setScriptText("""
                local inventory = redis.call('GET', KEYS[1])

                if not inventory then
                    return -1
                end

                if redis.call('EXISTS', KEYS[2]) == 1 then
                    return -2
                end

                if tonumber(inventory) < tonumber(ARGV[1]) then
                    return 0
                end

                local expiresAt = tonumber(ARGV[2]) +
                                  tonumber(ARGV[3])

                redis.call('DECRBY', KEYS[1], ARGV[1])

                redis.call(
                    'HSET',
                    KEYS[2],
                    'ticketTypeId', ARGV[4],
                    'quantity', ARGV[1],
                    'status', 'ACTIVE',
                    'expiresAt', expiresAt
                )

                redis.call(
                    'ZADD',
                    KEYS[3],
                    expiresAt,
                    ARGV[5]
                )

                return 1
                """);

        this.reserveScript.setResultType(Long.class);

        this.expireScript = new DefaultRedisScript<>();

        this.expireScript.setScriptText("""
                local expiredIds = redis.call(
                    'ZRANGEBYSCORE',
                    KEYS[1],
                    '-inf',
                    ARGV[1],
                    'LIMIT',
                    0,
                    ARGV[2]
                )

                local releasedCount = 0

                for _, reservationId in ipairs(expiredIds) do

                    local reservationKey =
                        ARGV[3] .. reservationId

                    local status = redis.call(
                        'HGET',
                        reservationKey,
                        'status'
                    )

                    if status == 'ACTIVE' then

                        local ticketTypeId = redis.call(
                            'HGET',
                            reservationKey,
                            'ticketTypeId'
                        )

                        local quantity = tonumber(
                            redis.call(
                                'HGET',
                                reservationKey,
                                'quantity'
                            )
                        )

                        if ticketTypeId and quantity then

                            redis.call(
                                'INCRBY',
                                ARGV[4] .. ticketTypeId,
                                quantity
                            )

                            redis.call(
                                'HSET',
                                reservationKey,
                                'status',
                                'EXPIRED'
                            )

                            releasedCount = releasedCount + 1
                        end
                    end

                    redis.call(
                        'ZREM',
                        KEYS[1],
                        reservationId
                    )
                end

                return releasedCount
                """);

        this.expireScript.setResultType(Long.class);
    }

    public void initializeInventory(
            String ticketTypeId,
            int availableQuantity) {

        if (availableQuantity < 0) {
            throw new IllegalArgumentException(
                    "Inventory cannot be negative"
            );
        }

        String key = INVENTORY_KEY_PREFIX + ticketTypeId;

        redisTemplate.opsForValue().setIfAbsent(
                key,
                String.valueOf(availableQuantity)
        );
    }

    public boolean reserveTickets(
            String ticketTypeId,
            String reservationId,
            int quantity) {

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Reservation quantity must be positive"
            );
        }

        long now = System.currentTimeMillis() / 1000;

        Long result = redisTemplate.execute(
                reserveScript,
                List.of(
                        INVENTORY_KEY_PREFIX + ticketTypeId,
                        RESERVATION_KEY_PREFIX + reservationId,
                        EXPIRY_KEY
                ),
                String.valueOf(quantity),
                String.valueOf(now),
                String.valueOf(HOLD_DURATION_SECONDS),
                ticketTypeId,
                reservationId
        );

        return result != null && result == 1L;
    }

    public Long getAvailableInventory(String ticketTypeId) {

        String value = redisTemplate.opsForValue().get(
                INVENTORY_KEY_PREFIX + ticketTypeId
        );

        return value == null ? null : Long.valueOf(value);
    }

    public Long releaseExpiredReservations(int batchSize) {

        if (batchSize <= 0) {
            throw new IllegalArgumentException(
                    "Batch size must be positive"
            );
        }

        long now = System.currentTimeMillis() / 1000;

        return redisTemplate.execute(
                expireScript,
                List.of(EXPIRY_KEY),
                String.valueOf(now),
                String.valueOf(batchSize),
                RESERVATION_KEY_PREFIX,
                INVENTORY_KEY_PREFIX
        );
    }


    public boolean releaseReservation(String reservationId) {
        return releaseReservation(
                reservationId,
                ReservationStatus.CANCELLED
        );
    }

    public boolean releaseReservation(
            String reservationId,
            ReservationStatus terminalStatus
    ) {
        if (terminalStatus != ReservationStatus.CANCELLED
                && terminalStatus != ReservationStatus.EXPIRED) {
            throw new IllegalArgumentException(
                    "Terminal status must be CANCELLED or EXPIRED"
            );
        }

        DefaultRedisScript<Long> releaseScript =
                new DefaultRedisScript<>();

        releaseScript.setScriptText("""
            local status = redis.call('HGET', KEYS[1], 'status')
            local targetStatus = ARGV[2]

            -- Already released: safe retry, no second inventory increment.
            if status == targetStatus then
                return 1
            end

            -- Only ACTIVE reservations can release inventory.
                if status ~= 'ACTIVE' and status ~= 'PAYMENT_PENDING' then
                    return 0
                end

            local ticketTypeId =
                redis.call('HGET', KEYS[1], 'ticketTypeId')

            local quantity =
                tonumber(redis.call('HGET', KEYS[1], 'quantity'))

            if not ticketTypeId or not quantity then
                return -1
            end

            local inventoryKey = ARGV[1] .. ticketTypeId

            -- Do not silently recreate missing inventory.
            if redis.call('EXISTS', inventoryKey) == 0 then
                return -2
            end

            redis.call('INCRBY', inventoryKey, quantity)

            redis.call(
                'HSET',
                KEYS[1],
                'status',
                targetStatus
            )

            redis.call('ZREM', KEYS[2], ARGV[3])

            return 1
            """);

        releaseScript.setResultType(Long.class);

        Long result = redisTemplate.execute(
                releaseScript,
                List.of(
                        RESERVATION_KEY_PREFIX + reservationId,
                        EXPIRY_KEY
                ),
                INVENTORY_KEY_PREFIX,
                terminalStatus.name(),
                reservationId
        );

        return result != null && result == 1L;
    }

    public boolean confirmReservation(String reservationId) {

        DefaultRedisScript<Long> confirmScript = new DefaultRedisScript<>();

        confirmScript.setScriptText("""
        local status = redis.call('HGET', KEYS[1], 'status')

        if status == 'CONFIRMED' then
            return 1
        end

        if status ~= 'ACTIVE' then
            return 0
        end

        redis.call(
            'HSET',
            KEYS[1],
            'status',
            'CONFIRMED'
        )

        redis.call('ZREM', KEYS[2], ARGV[1])

        return 1
        """);

        confirmScript.setResultType(Long.class);

        Long result = redisTemplate.execute(
                confirmScript,
                List.of(
                        RESERVATION_KEY_PREFIX + reservationId,
                        EXPIRY_KEY
                ),
                reservationId
        );

        return result != null && result == 1L;
    }


}
