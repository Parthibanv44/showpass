package com.showpass.service.impl;

import com.showpass.model.enums.ReservationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReservationRedisServiceIntegrationTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(
                    DockerImageName.parse("redis:7-alpine")
            ).withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add(
                "spring.data.redis.port",
                () -> REDIS.getMappedPort(6379)
        );
    }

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

            // 4. Release expired reservation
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

            // 7. Verify expiry entry was removed
            assertNull(
                    redisTemplate.opsForZSet().score(expiryKey, reservationId)
            );

            // 8. Verify duplicate release is idempotent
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

    @Test
    void shouldRejectReservationWhenInventoryIsInsufficient() {

        String ticketTypeId = "test-" + UUID.randomUUID();
        String reservationId = "test-" + UUID.randomUUID();

        String inventoryKey = "ticket:inventory:" + ticketTypeId;

        try {
            reservationRedisService.initializeInventory(ticketTypeId, 2);

            boolean reserved = reservationRedisService.reserveTickets(
                    ticketTypeId,
                    reservationId,
                    3
            );

            assertFalse(reserved);

            assertEquals(
                    2L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            assertNull(
                    redisTemplate.opsForHash().get(
                            "reservation:" + reservationId,
                            "status"
                    )
            );

        } finally {
            redisTemplate.delete(inventoryKey);
            redisTemplate.delete("reservation:" + reservationId);
            redisTemplate.opsForZSet().remove(
                    "reservation:expiry",
                    reservationId
            );
        }
    }

    @Test
    void shouldRejectDuplicateReservationId() {

        String ticketTypeId = "test-" + UUID.randomUUID();
        String reservationId = "test-" + UUID.randomUUID();

        String inventoryKey = "ticket:inventory:" + ticketTypeId;
        String reservationKey = "reservation:" + reservationId;

        try {
            reservationRedisService.initializeInventory(ticketTypeId, 5);

            boolean firstReservation = reservationRedisService.reserveTickets(
                    ticketTypeId,
                    reservationId,
                    2
            );

            boolean duplicateReservation = reservationRedisService.reserveTickets(
                    ticketTypeId,
                    reservationId,
                    2
            );

            assertTrue(firstReservation);
            assertFalse(duplicateReservation);

            // Inventory should only be deducted once.
            assertEquals(
                    3L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

        } finally {
            redisTemplate.delete(inventoryKey);
            redisTemplate.delete(reservationKey);
            redisTemplate.opsForZSet().remove(
                    "reservation:expiry",
                    reservationId
            );
        }
    }

    @Test
    void shouldRejectZeroOrNegativeReservationQuantity() {

        String ticketTypeId = "test-" + UUID.randomUUID();

        String inventoryKey = "ticket:inventory:" + ticketTypeId;

        try {
            reservationRedisService.initializeInventory(ticketTypeId, 5);

            assertThrows(
                    IllegalArgumentException.class,
                    () -> reservationRedisService.reserveTickets(
                            ticketTypeId,
                            "test-" + UUID.randomUUID(),
                            0
                    )
            );

            assertThrows(
                    IllegalArgumentException.class,
                    () -> reservationRedisService.reserveTickets(
                            ticketTypeId,
                            "test-" + UUID.randomUUID(),
                            -2
                    )
            );

            // Inventory must remain unchanged.
            assertEquals(
                    5L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

        } finally {
            redisTemplate.delete(inventoryKey);
        }
    }

    @Test
    void shouldNotOverwriteExistingInventoryDuringReinitialization() {

        String ticketTypeId = "test-" + UUID.randomUUID();
        String reservationId = "test-" + UUID.randomUUID();

        String inventoryKey = "ticket:inventory:" + ticketTypeId;
        String reservationKey = "reservation:" + reservationId;

        try {
            // Initial inventory
            reservationRedisService.initializeInventory(ticketTypeId, 100);

            // Reserve 20 tickets
            assertTrue(
                    reservationRedisService.reserveTickets(
                            ticketTypeId,
                            reservationId,
                            20
                    )
            );

            assertEquals(
                    80L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

            // Attempt to initialize inventory again
            reservationRedisService.initializeInventory(ticketTypeId, 100);

            // Existing inventory must remain unchanged
            assertEquals(
                    80L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

        } finally {
            redisTemplate.delete(inventoryKey);
            redisTemplate.delete(reservationKey);
            redisTemplate.opsForZSet().remove(
                    "reservation:expiry",
                    reservationId
            );
        }
    }

    @Test
    void shouldPreventOversellingDuringConcurrentReservations()
            throws Exception {

        String ticketTypeId = "concurrent-" + UUID.randomUUID();

        int initialInventory = 10;
        int concurrentRequests = 20;

        CountDownLatch readyLatch =
                new CountDownLatch(concurrentRequests);

        CountDownLatch startLatch =
                new CountDownLatch(1);

        var executor = Executors.newFixedThreadPool(concurrentRequests);

        List<String> reservationIds = new ArrayList<>();
        String inventoryKey = "ticket:inventory:" + ticketTypeId;

        try {
            reservationRedisService.initializeInventory(
                    ticketTypeId,
                    initialInventory
            );

            List<Callable<Boolean>> tasks = new ArrayList<>();

            for (int i = 0; i < concurrentRequests; i++) {

                String reservationId = UUID.randomUUID().toString();
                reservationIds.add(reservationId);

                tasks.add(() -> {
                    readyLatch.countDown();
                    startLatch.await();

                    return reservationRedisService.reserveTickets(
                            ticketTypeId,
                            reservationId,
                            1
                    );
                });
            }

            var futures = tasks.stream()
                    .map(executor::submit)
                    .toList();

            // Wait until all worker threads are ready.
            assertTrue(
                    readyLatch.await(10, TimeUnit.SECONDS),
                    "All worker threads should be ready"
            );

            // Release all requests together.
            startLatch.countDown();

            long successfulReservations = 0;

            for (var future : futures) {
                if (future.get(10, TimeUnit.SECONDS)) {
                    successfulReservations++;
                }
            }

            assertEquals(10, successfulReservations);

            assertEquals(
                    0L,
                    reservationRedisService.getAvailableInventory(ticketTypeId)
            );

        } finally {
            startLatch.countDown();
            executor.shutdownNow();

            redisTemplate.delete(inventoryKey);

            for (String reservationId : reservationIds) {
                redisTemplate.delete("reservation:" + reservationId);

                redisTemplate.opsForZSet()
                        .remove("reservation:expiry", reservationId);
            }
        }
    }
}