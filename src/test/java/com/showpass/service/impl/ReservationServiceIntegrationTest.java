package com.showpass.service.impl;

import com.showpass.dto.request.ReservationRequest;
import com.showpass.dto.response.ReservationResponse;
import com.showpass.model.Event;
import com.showpass.model.Reservation;
import com.showpass.model.TicketType;
import com.showpass.model.User;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.ReservationStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.ReservationRepository;
import com.showpass.repository.TicketTypeRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@Testcontainers
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReservationServiceIntegrationTest {


    @Container
    static final MongoDBContainer MONGO =
            new MongoDBContainer(
                    DockerImageName.parse("mongo:8")
            );

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(
                    DockerImageName.parse("redis:7-alpine")
            ).withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {

        registry.add(
                "spring.data.mongodb.uri",
                MONGO::getReplicaSetUrl
        );

        registry.add(
                "spring.data.redis.host",
                REDIS::getHost
        );

        registry.add(
                "spring.data.redis.port",
                () -> REDIS.getMappedPort(6379)
        );
    }

    @Autowired
    private ReservationService reservationService;

    @MockitoSpyBean
    private ReservationRepository reservationRepository;

    @Autowired
    private TicketTypeRepository ticketTypeRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReservationRedisService reservationRedisService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void shouldCreateReservationInMongoAndDeductInventoryInRedis() {

        // 1. Create customer
        User user = new User();
        user.setName("Integration Customer");
        user.setEmail("customer-" + UUID.randomUUID() + "@example.com");
        user.setPassword("encoded-password");
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);

        user = userRepository.save(user);

        // 2. Create published event
        Event event = new Event();
        event.setTitle("Integration Test Event");
        event.setCategory("Technology");
        event.setOrganizerId("organizer-test");
        event.setVenueId("venue-test");
        event.setStartDateTime(Instant.now().plusSeconds(3600));
        event.setEndDateTime(Instant.now().plusSeconds(7200));
        event.setStatus(EventStatus.PUBLISHED);

        event = eventRepository.save(event);

        // 3. Create ticket type
        TicketType ticketType = new TicketType();
        ticketType.setEventId(event.getId());
        ticketType.setName("Regular");
        ticketType.setDescription("Integration test ticket");
        ticketType.setPrice(new BigDecimal("999.00"));
        ticketType.setTotalQuantity(10);
        ticketType.setAvailableQuantity(10);
        ticketType.setSoldQuantity(0);
        ticketType.setMaxPerOrder(5);
        ticketType.setActive(true);

        ticketType = ticketTypeRepository.save(ticketType);

        // 4. Create reservation request
        ReservationRequest request = new ReservationRequest();
        request.setTicketTypeId(ticketType.getId());
        request.setQuantity(2);

        // 5. Execute actual service
        ReservationResponse response =
                reservationService.createReservation(
                        request,
                        user.getEmail()
                );

        // 6. Verify MongoDB reservation
        Reservation savedReservation =
                reservationRepository.findById(response.getId())
                        .orElseThrow();

        assertEquals(ReservationStatus.ACTIVE, savedReservation.getStatus());
        assertEquals(2, savedReservation.getQuantity());
        assertEquals(user.getId(), savedReservation.getUserId());

        // 7. Verify Redis inventory
        assertEquals(
                8L,
                reservationRedisService.getAvailableInventory(ticketType.getId())
        );

        // 8. Cancel the reservation
        reservationService.cancelReservation(
                response.getId(),
                user.getEmail()
        );

        // 9. Verify MongoDB status is CANCELLED
        Reservation cancelledReservation =
                reservationRepository.findById(response.getId())
                        .orElseThrow();

        assertEquals(
                ReservationStatus.CANCELLED,
                cancelledReservation.getStatus()
        );

        // 10. Verify Redis inventory is restored
        assertEquals(
                10L,
                reservationRedisService.getAvailableInventory(ticketType.getId())
        );
    }

    @Test
    void shouldRestoreRedisInventoryWhenMongoSaveFails() {

        // 1. Create customer
        User user = new User();
        user.setName("Rollback Test Customer");
        user.setEmail("rollback-" + UUID.randomUUID() + "@example.com");
        user.setPassword("encoded-password");
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);

        user = userRepository.save(user);

        // 2. Create published event
        Event event = new Event();
        event.setTitle("Rollback Integration Event");
        event.setCategory("Technology");
        event.setOrganizerId("organizer-test");
        event.setVenueId("venue-test");
        event.setStartDateTime(Instant.now().plusSeconds(3600));
        event.setEndDateTime(Instant.now().plusSeconds(7200));
        event.setStatus(EventStatus.PUBLISHED);

        event = eventRepository.save(event);

        // 3. Create ticket type
        TicketType ticketType = new TicketType();
        ticketType.setEventId(event.getId());
        ticketType.setName("Rollback Regular");
        ticketType.setDescription("Rollback test ticket");
        ticketType.setPrice(new BigDecimal("999.00"));
        ticketType.setTotalQuantity(10);
        ticketType.setAvailableQuantity(10);
        ticketType.setSoldQuantity(0);
        ticketType.setMaxPerOrder(5);
        ticketType.setActive(true);

        ticketType = ticketTypeRepository.save(ticketType);

        // 4. Simulate MongoDB save failure
        doThrow(new RuntimeException("Simulated MongoDB failure"))
                .when(reservationRepository)
                .save(any(Reservation.class));

        // 5. Create reservation should fail
        ReservationRequest request = new ReservationRequest();
        request.setTicketTypeId(ticketType.getId());
        request.setQuantity(2);
        String customerEmail = user.getEmail();
        assertThrows(
                RuntimeException.class,
                () -> reservationService.createReservation(
                        request,
                        customerEmail
                )
        );

        // 6. Verify Redis inventory was restored
        assertEquals(
                10L,
                reservationRedisService.getAvailableInventory(ticketType.getId())
        );
    }

    @Test
    void shouldRestoreInventoryAfterConcurrentCancellations()
            throws Exception {

        String customerEmail =
                "concurrent-cancel-" + UUID.randomUUID() + "@example.com";

        // 1. Create customer
        User user = new User();
        user.setName("Concurrent Cancellation Customer");
        user.setEmail(customerEmail);
        user.setPassword("encoded-password");
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);

        user = userRepository.save(user);

        // 2. Create published event
        Event event = new Event();
        event.setTitle("Concurrent Cancellation Event");
        event.setCategory("Technology");
        event.setOrganizerId("organizer-test");
        event.setVenueId("venue-test");
        event.setStartDateTime(Instant.now().plusSeconds(3600));
        event.setEndDateTime(Instant.now().plusSeconds(7200));
        event.setStatus(EventStatus.PUBLISHED);

        event = eventRepository.save(event);

        // 3. Create ticket type
        TicketType ticketType = new TicketType();
        ticketType.setEventId(event.getId());
        ticketType.setName("Concurrent Cancellation Regular");
        ticketType.setDescription("Concurrent cancellation test");
        ticketType.setPrice(new BigDecimal("999.00"));
        ticketType.setTotalQuantity(10);
        ticketType.setAvailableQuantity(10);
        ticketType.setSoldQuantity(0);
        ticketType.setMaxPerOrder(5);
        ticketType.setActive(true);

        ticketType = ticketTypeRepository.save(ticketType);

        // 4. Create five reservations
        List<String> reservationIds = new ArrayList<>();

        for (int i = 0; i < 5; i++) {

            ReservationRequest request = new ReservationRequest();
            request.setTicketTypeId(ticketType.getId());
            request.setQuantity(1);

            ReservationResponse response =
                    reservationService.createReservation(
                            request,
                            customerEmail
                    );

            reservationIds.add(response.getId());
        }

        // 5. Verify inventory deduction
        assertEquals(
                5L,
                reservationRedisService.getAvailableInventory(ticketType.getId())
        );

        // 6. Prepare concurrent cancellation
        int concurrentCancellations = reservationIds.size();

        CountDownLatch readyLatch =
                new CountDownLatch(concurrentCancellations);

        CountDownLatch startLatch =
                new CountDownLatch(1);

        var executor =
                Executors.newFixedThreadPool(concurrentCancellations);

        try {

            List<Future<Boolean>> futures =
                    new ArrayList<>();

            for (String reservationId : reservationIds) {

                futures.add(executor.submit(() -> {

                    readyLatch.countDown();
                    startLatch.await();

                    reservationService.cancelReservation(
                            reservationId,
                            customerEmail
                    );

                    return true;
                }));
            }

            // Wait until all cancellation threads are ready.
            assertTrue(
                    readyLatch.await(10, TimeUnit.SECONDS),
                    "All cancellation threads should be ready"
            );

            // Start all cancellations together.
            startLatch.countDown();

            int successfulCancellations = 0;

            for (var future : futures) {
                if (future.get(10, TimeUnit.SECONDS)) {
                    successfulCancellations++;
                }
            }

            // 7. Verify all cancellations succeeded.
            assertEquals(5, successfulCancellations);

            // 8. Verify inventory was completely restored.
            assertEquals(
                    10L,
                    reservationRedisService.getAvailableInventory(
                            ticketType.getId()
                    )
            );

            // 9. Verify all MongoDB reservations are CANCELLED.
            for (String reservationId : reservationIds) {

                Reservation reservation =
                        reservationRepository.findById(reservationId)
                                .orElseThrow();

                assertEquals(
                        ReservationStatus.CANCELLED,
                        reservation.getStatus()
                );
            }

        } finally {
            startLatch.countDown();
            executor.shutdownNow();
        }
    }
}