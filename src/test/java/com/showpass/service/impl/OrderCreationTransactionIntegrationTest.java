
package com.showpass.service.impl;

import com.showpass.exception.BadRequestException;
import com.showpass.model.Event;
import com.showpass.model.Order;
import com.showpass.model.PromoCode;
import com.showpass.model.PromoCodeRedemption;
import com.showpass.model.PromoCodeUserUsage;
import com.showpass.model.User;
import com.showpass.model.enums.DiscountType;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.OrderStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.OrderRepository;
import com.showpass.repository.PromoCodeRedemptionRepository;
import com.showpass.repository.PromoCodeRepository;
import com.showpass.repository.PromoCodeUserUsageRepository;
import com.showpass.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class OrderCreationTransactionIntegrationTest {

    @Autowired
    private OrderCreationTransactionService transactionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private PromoCodeRepository promoCodeRepository;

    @Autowired
    private PromoCodeUserUsageRepository usageRepository;

    @Autowired
    private PromoCodeRedemptionRepository redemptionRepository;

    private User customer;
    private Event event;
    private PromoCode promoCode;
    private PromoCodeUserUsage existingUsage;

    private String reservationId;

    @BeforeEach
    void setUp() {

        String suffix = UUID.randomUUID().toString();

        reservationId = "reservation-" + suffix;

        customer = new User();
        customer.setName("Order Transaction Customer");
        customer.setEmail("order-" + suffix + "@example.com");
        customer.setPassword("test-password");
        customer.setRole(UserRole.CUSTOMER);
        customer.setActive(true);
        customer = userRepository.save(customer);

        event = new Event();
        event.setTitle("Order Transaction Test");
        event.setCategory("Technology");
        event.setOrganizerId("test-organizer");
        event.setVenueId("test-venue");
        event.setStartDateTime(Instant.now().plusSeconds(86400));
        event.setEndDateTime(Instant.now().plusSeconds(90000));
        event.setStatus(EventStatus.PUBLISHED);
        event = eventRepository.save(event);

        promoCode = new PromoCode();
        promoCode.setEventId(event.getId());
        promoCode.setCode(("TEST" + suffix.substring(0, 8))
                .toUpperCase());
        promoCode.setDiscountType(DiscountType.FIXED);
        promoCode.setDiscountValue(new BigDecimal("300.00"));
        promoCode.setMinimumOrderAmount(BigDecimal.ZERO);
        promoCode.setMaxTotalUses(10);
        promoCode.setMaxUsesPerUser(1);
        promoCode.setUsedCount(0);
        promoCode.setValidFrom(Instant.now().minusSeconds(60));
        promoCode.setExpiresAt(Instant.now().plusSeconds(3600));
        promoCode.setActive(true);

        promoCode = promoCodeRepository.save(promoCode);
    }

    @AfterEach
    void tearDown() {

        if (reservationId != null) {
            orderRepository.findByReservationId(reservationId)
                    .ifPresent(order -> {
                        redemptionRepository.findByOrderId(order.getId())
                                .ifPresent(redemption ->
                                        redemptionRepository.deleteById(
                                                redemption.getId()
                                        )
                                );

                        orderRepository.deleteById(order.getId());
                    });
        }

        if (promoCode != null) {

            redemptionRepository.deleteAll(
                    redemptionRepository.findByPromoCodeIdAndUserId(
                            promoCode.getId(),
                            customer.getId()
                    )
            );

            usageRepository.findByPromoCodeIdAndUserId(
                    promoCode.getId(),
                    customer.getId()
            ).ifPresent(usage ->
                    usageRepository.deleteById(usage.getId())
            );

            promoCodeRepository.deleteById(promoCode.getId());
        }

        if (event != null) {
            eventRepository.deleteById(event.getId());
        }

        if (customer != null) {
            userRepository.deleteById(customer.getId());
        }
    }

    private Order createOrder() {

        Order order = new Order();

        order.setReservationId(reservationId);
        order.setUserId(customer.getId());
        order.setEventId(event.getId());
        order.setTicketTypeId("test-ticket-type");
        order.setQuantity(2);
        order.setUnitPrice(new BigDecimal("999.00"));
        order.setSubtotalAmount(new BigDecimal("1998.00"));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("1998.00"));
        order.setCurrency("INR");
        order.setStatus(OrderStatus.PENDING);

        return order;
    }

    @Test
    void shouldPersistOrderWithDiscountAndRedemption() {

        Order savedOrder = transactionService.createOrder(
                createOrder(),
                promoCode.getCode(),
                customer.getEmail()
        );

        Order persistedOrder = orderRepository.findById(
                savedOrder.getId()
        ).orElseThrow();

        assertEquals(
                new BigDecimal("1998.00"),
                persistedOrder.getSubtotalAmount()
        );

        assertEquals(
                new BigDecimal("300.00"),
                persistedOrder.getDiscountAmount()
        );

        assertEquals(
                new BigDecimal("1698.00"),
                persistedOrder.getTotalAmount()
        );

        assertEquals(promoCode.getId(), persistedOrder.getPromoCodeId());
        assertEquals(promoCode.getCode(), persistedOrder.getPromoCode());

        PromoCode updatedPromo = promoCodeRepository
                .findById(promoCode.getId())
                .orElseThrow();

        assertEquals(1, updatedPromo.getUsedCount());

        PromoCodeUserUsage usage = usageRepository
                .findByPromoCodeIdAndUserId(
                        promoCode.getId(),
                        customer.getId()
                ).orElseThrow();

        assertEquals(1, usage.getUsedCount());

        assertTrue(
                redemptionRepository.findByOrderId(savedOrder.getId())
                        .isPresent()
        );
    }

    @Test
    void shouldRollbackOrderAndPromoUsageWhenUserLimitIsReached() {

        existingUsage = new PromoCodeUserUsage();
        existingUsage.setPromoCodeId(promoCode.getId());
        existingUsage.setUserId(customer.getId());
        existingUsage.setUsedCount(1);

        existingUsage = usageRepository.save(existingUsage);

        assertThrows(
                BadRequestException.class,
                () -> transactionService.createOrder(
                        createOrder(),
                        promoCode.getCode(),
                        customer.getEmail()
                )
        );

        // The order saved before redemption must have rolled back.
        assertTrue(
                orderRepository.findByReservationId(reservationId).isEmpty()
        );

        // The total promo usage increment must also have rolled back.
        PromoCode updatedPromo = promoCodeRepository
                .findById(promoCode.getId())
                .orElseThrow();

        assertEquals(0, updatedPromo.getUsedCount());

        // The customer's existing usage must remain unchanged.
        PromoCodeUserUsage updatedUsage = usageRepository
                .findByPromoCodeIdAndUserId(
                        promoCode.getId(),
                        customer.getId()
                ).orElseThrow();

        assertEquals(1, updatedUsage.getUsedCount());
    }
}
