
package com.showpass.service.impl;

import com.showpass.dto.response.PromoCodeRedemptionResponse;
import com.showpass.model.Order;
import com.showpass.model.enums.OrderStatus;
import com.showpass.repository.OrderRepository;
import com.showpass.service.PromoCodeService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderCreationTransactionServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PromoCodeService promoCodeService;

    @InjectMocks
    private OrderCreationTransactionService transactionService;

    private Order order;

    @BeforeEach
    void setUp() {
        order = new Order();
        order.setReservationId("reservation-123");
        order.setUserId("user-123");
        order.setEventId("event-123");
        order.setTicketTypeId("ticket-123");
        order.setQuantity(2);
        order.setUnitPrice(new BigDecimal("999.00"));
        order.setSubtotalAmount(new BigDecimal("1998.00"));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("1998.00"));
    }

    @Test
    void shouldCreateOrderWithoutPromoCode() {

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> {
                    Order saved = invocation.getArgument(0);
                    saved.setId("order-123");
                    return saved;
                });

        Order result = transactionService.createOrder(
                order,
                null,
                "customer@example.com"
        );

        assertEquals("order-123", result.getId());
        assertEquals(
                new BigDecimal("1998.00"),
                result.getSubtotalAmount()
        );
        assertEquals(
                BigDecimal.ZERO,
                result.getDiscountAmount()
        );
        assertEquals(
                new BigDecimal("1998.00"),
                result.getTotalAmount()
        );

        verify(promoCodeService, never()).redeemPromoCode(
                anyString(),
                anyString(),
                anyString(),
                any(BigDecimal.class),
                anyString()
        );
    }

    @Test
    void shouldCreateOrderWithDiscountedAmount() {

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> {
                    Order saved = invocation.getArgument(0);
                    if (saved.getId() == null) {
                        saved.setId("order-123");
                    }
                    return saved;
                });

        when(promoCodeService.redeemPromoCode(
                eq("event-123"),
                eq("WELCOME20"),
                eq("order-123"),
                eq(new BigDecimal("1998.00")),
                eq("customer@example.com")
        )).thenReturn(
                new PromoCodeRedemptionResponse(
                        "redemption-123",
                        "promo-123",
                        "order-123",
                        "WELCOME20",
                        new BigDecimal("300.00"),
                        Instant.now()
                )
        );

        Order result = transactionService.createOrder(
                order,
                "WELCOME20",
                "customer@example.com"
        );

        assertEquals(new BigDecimal("1998.00"), result.getSubtotalAmount());
        assertEquals(new BigDecimal("300.00"), result.getDiscountAmount());
        assertEquals(new BigDecimal("1698.00"), result.getTotalAmount());
        assertEquals("promo-123", result.getPromoCodeId());
        assertEquals("WELCOME20", result.getPromoCode());

        verify(orderRepository, times(2)).save(any(Order.class));
    }

    @Test
    void shouldPropagatePromoFailure() {

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> {
                    Order saved = invocation.getArgument(0);
                    saved.setId("order-123");
                    return saved;
                });

        when(promoCodeService.redeemPromoCode(
                anyString(),
                anyString(),
                anyString(),
                any(BigDecimal.class),
                anyString()
        )).thenThrow(new IllegalStateException("Promo redemption failed"));

        assertThrows(
                IllegalStateException.class,
                () -> transactionService.createOrder(
                        order,
                        "WELCOME20",
                        "customer@example.com"
                )
        );
    }
}
