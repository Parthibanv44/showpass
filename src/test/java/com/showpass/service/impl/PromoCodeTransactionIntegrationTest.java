
package com.showpass.service.impl;

import com.showpass.exception.BadRequestException;
import com.showpass.model.Event;
import com.showpass.model.PromoCode;
import com.showpass.model.PromoCodeUserUsage;
import com.showpass.model.User;
import com.showpass.model.enums.DiscountType;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.PromoCodeRepository;
import com.showpass.repository.PromoCodeRedemptionRepository;
import com.showpass.repository.PromoCodeUserUsageRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.PromoCodeService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PromoCodeTransactionIntegrationTest {

    @Autowired
    private PromoCodeService promoCodeService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private PromoCodeRepository promoCodeRepository;

    @Autowired
    private PromoCodeUserUsageRepository usageRepository;

    @Autowired
    private PromoCodeRedemptionRepository redemptionRepository;

    private User customer;
    private Event event;
    private PromoCode promoCode;
    private PromoCodeUserUsage usage;
    private User secondCustomer;

    @BeforeEach
    void setUp() {

        String suffix = UUID.randomUUID().toString();

        customer = new User();
        customer.setName("Promo Test Customer");
        customer.setEmail("promo-" + suffix + "@example.com");
        customer.setPassword("test-password");
        customer.setRole(UserRole.CUSTOMER);
        customer.setActive(true);
        customer = userRepository.save(customer);

        event = new Event();
        event.setTitle("Promo Integration Test");
        event.setCategory("Technology");
        event.setOrganizerId("test-organizer");
        event.setVenueId("test-venue");
        event.setStartDateTime(Instant.now().plusSeconds(86400));
        event.setEndDateTime(Instant.now().plusSeconds(90000));
        event.setStatus(EventStatus.PUBLISHED);
        event = eventRepository.save(event);

        promoCode = new PromoCode();
        promoCode.setEventId(event.getId());
        promoCode.setCode("TEST" + suffix.substring(0, 8)
                .toUpperCase());
        promoCode.setDiscountType(DiscountType.PERCENTAGE);
        promoCode.setDiscountValue(new BigDecimal("20"));
        promoCode.setMinimumOrderAmount(BigDecimal.ZERO);
        promoCode.setMaxTotalUses(10);
        promoCode.setMaxUsesPerUser(1);
        promoCode.setUsedCount(0);
        promoCode.setValidFrom(Instant.now().minusSeconds(60));
        promoCode.setExpiresAt(Instant.now().plusSeconds(3600));
        promoCode.setActive(true);
        promoCode = promoCodeRepository.save(promoCode);

        // Customer has already used their one allowed redemption.
        usage = new PromoCodeUserUsage();
        usage.setPromoCodeId(promoCode.getId());
        usage.setUserId(customer.getId());
        usage.setUsedCount(1);
        usage = usageRepository.save(usage);
    }

    @AfterEach
    void tearDown() {

        if (promoCode != null) {

            if (customer != null) {
                redemptionRepository.deleteAll(
                        redemptionRepository.findByPromoCodeIdAndUserId(
                                promoCode.getId(), customer.getId()
                        )
                );

                usageRepository.findByPromoCodeIdAndUserId(
                        promoCode.getId(), customer.getId()
                ).ifPresent(usageRepository::delete);
            }

            if (secondCustomer != null) {
                redemptionRepository.deleteAll(
                        redemptionRepository.findByPromoCodeIdAndUserId(
                                promoCode.getId(), secondCustomer.getId()
                        )
                );

                usageRepository.findByPromoCodeIdAndUserId(
                        promoCode.getId(), secondCustomer.getId()
                ).ifPresent(usageRepository::delete);
            }

            promoCodeRepository.deleteById(promoCode.getId());
        }

        if (event != null) {
            eventRepository.deleteById(event.getId());
        }

        if (customer != null) {
            userRepository.deleteById(customer.getId());
        }

        if (secondCustomer != null) {
            userRepository.deleteById(secondCustomer.getId());
        }
    }

    @Test
    void shouldRollbackTotalUsageWhenCustomerLimitIsReached() {

        assertEquals(0, promoCode.getUsedCount());

        assertThrows(
                BadRequestException.class,
                () -> promoCodeService.redeemPromoCode(
                        event.getId(),
                        promoCode.getCode(),
                        "order-" + UUID.randomUUID(),
                        new BigDecimal("1000.00"),
                        customer.getEmail()
                )
        );

        // Reload from MongoDB, not the old in-memory object.
        PromoCode updatedPromo =
                promoCodeRepository.findById(promoCode.getId())
                        .orElseThrow();

        PromoCodeUserUsage updatedUsage =
                usageRepository.findByPromoCodeIdAndUserId(
                        promoCode.getId(),
                        customer.getId()
                ).orElseThrow();

        assertEquals(
                0,
                updatedPromo.getUsedCount(),
                "Total usage increment must be rolled back"
        );

        assertEquals(
                1,
                updatedUsage.getUsedCount(),
                "Customer usage must remain unchanged"
        );
    }

    @Test
    void shouldAllowOnlyOneCustomerToRedeemFinalSlot()
            throws Exception {

        // Arrange: campaign has exactly one slot remaining.
        promoCode.setUsedCount(9);
        promoCode = promoCodeRepository.save(promoCode);

        // Customer 1 has no previous usage.
        usage.setUsedCount(0);
        usageRepository.save(usage);

        // Create customer 2.
        secondCustomer = new User();
        secondCustomer.setName("Second Promo Customer");
        secondCustomer.setEmail(
                "promo-second-" + UUID.randomUUID() + "@example.com"
        );
        secondCustomer.setPassword("test-password");
        secondCustomer.setRole(UserRole.CUSTOMER);
        secondCustomer.setActive(true);
        secondCustomer = userRepository.save(secondCustomer);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Callable<Boolean> customerOneAttempt = () -> {
                ready.countDown();
                start.await();

                try {
                    promoCodeService.redeemPromoCode(
                            event.getId(),
                            promoCode.getCode(),
                            "order-concurrent-1",
                            new BigDecimal("1000.00"),
                            customer.getEmail()
                    );
                    return true;
                } catch (RuntimeException exception) {
                    return false;
                }
            };

            Callable<Boolean> customerTwoAttempt = () -> {
                ready.countDown();
                start.await();

                try {
                    promoCodeService.redeemPromoCode(
                            event.getId(),
                            promoCode.getCode(),
                            "order-concurrent-2",
                            new BigDecimal("1000.00"),
                            secondCustomer.getEmail()
                    );
                    return true;
                } catch (RuntimeException exception) {
                    return false;
                }
            };

            Future<Boolean> firstResult =
                    executor.submit(customerOneAttempt);

            Future<Boolean> secondResult =
                    executor.submit(customerTwoAttempt);

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Both customers should be ready"
            );

            start.countDown();

            int successfulRedemptions =
                    (firstResult.get(30, TimeUnit.SECONDS) ? 1 : 0)
                            + (secondResult.get(30, TimeUnit.SECONDS) ? 1 : 0);

            // Exactly one customer must succeed.
            assertEquals(1, successfulRedemptions);

        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        // Reload actual persisted database state.
        PromoCode updatedPromo =
                promoCodeRepository.findById(promoCode.getId())
                        .orElseThrow();

        assertEquals(
                10,
                updatedPromo.getUsedCount(),
                "Campaign usage must never exceed its limit"
        );

        long firstCustomerRedemptions =
                redemptionRepository.countByPromoCodeIdAndUserId(
                        promoCode.getId(), customer.getId()
                );

        long secondCustomerRedemptions =
                redemptionRepository.countByPromoCodeIdAndUserId(
                        promoCode.getId(), secondCustomer.getId()
                );

        assertEquals(
                1,
                firstCustomerRedemptions + secondCustomerRedemptions,
                "Only one redemption record should exist"
        );
    }
}
