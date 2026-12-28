
package com.showpass.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ReservationRedisServiceIntegrationTest {

    @Autowired
    private ReservationRedisService reservationRedisService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void shouldReserveTicketsAndRestoreInventoryAfterExpiry() {

        String ticketTypeId = "test-" + UUID.randomUUID();
        String reservationId = "test-" + UUID.randomUUID();

        String inventoryKey = "ticket:inventory:" + ticketTypeId;
        String reservationKey = "reservation:" + reservationId;
        String expiryKey = "reservation:expiry";

        try {
            // 1. Initialize inventory
            reservationRedisService.initializeInventory(
                    ticketTypeId, 5
            );

            assertEquals(
                    5L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            // 2. Reserve 2 tickets
            boolean reserved = reservationRedisService.reserveTickets(
                    ticketTypeId, reservationId, 2
            );

            assertTrue(reserved);

            // 3. Verify inventory deduction
            assertEquals(
                    3L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            // 4. Force the reservation expiry score into the past
            redisTemplate.opsForZSet().add(
                    expiryKey,
                    reservationId,
                    (System.currentTimeMillis() / 1000) - 10
            );

            // 5. Release expired reservations
            Long released =
                    reservationRedisService.releaseExpiredReservations(100);

            assertEquals(1L, released);

            // 6. Verify inventory restoration
            assertEquals(
                    5L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            // 7. Verify reservation status
            Object status = redisTemplate.opsForHash().get(
                    reservationKey, "status"
            );

            assertEquals("EXPIRED", status);

            // 8. Verify duplicate expiry does not restore inventory again
            Long secondRelease =
                    reservationRedisService.releaseExpiredReservations(100);

            assertEquals(0L, secondRelease);

            assertEquals(
                    5L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

        } finally {
            redisTemplate.delete(inventoryKey);
            redisTemplate.delete(reservationKey);
            redisTemplate.opsForZSet().remove(expiryKey, reservationId);
        }
    }
}
