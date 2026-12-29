
package com.showpass.service.impl;

import com.showpass.model.enums.ReservationStatus;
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
            reservationRedisService.initializeInventory(ticketTypeId, 5);

            assertEquals(
                    5L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            // 2. Reserve two tickets
            boolean reserved = reservationRedisService.reserveTickets(
                    ticketTypeId,
                    reservationId,
                    2
            );

            assertTrue(reserved);

            // 3. Verify inventory deduction
            assertEquals(
                    3L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            // 4. Simulate the scheduler releasing an expired reservation
            boolean released = reservationRedisService.releaseReservation(
                    reservationId,
                    ReservationStatus.EXPIRED
            );

            assertTrue(released);

            // 5. Verify inventory restoration
            assertEquals(
                    5L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            // 6. Verify Redis reservation status
            Object status = redisTemplate.opsForHash().get(
                    reservationKey,
                    "status"
            );

            assertEquals("EXPIRED", status);

            // 7. Verify expiry sorted-set entry was removed
            assertFalse(
                    Boolean.TRUE.equals(
                            redisTemplate.opsForZSet()
                                    .score(expiryKey, reservationId) != null
                    )
            );

            // 8. Verify duplicate release does not restore inventory again
            boolean secondRelease = reservationRedisService.releaseReservation(
                    reservationId,
                    ReservationStatus.EXPIRED
            );

            assertTrue(secondRelease);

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
