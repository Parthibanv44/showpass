
package com.showpass.service.impl;

import com.showpass.dto.response.PromoCodeRedemptionResponse;
import com.showpass.model.Order;
import com.showpass.model.enums.OrderStatus;
import com.showpass.repository.OrderRepository;
import com.showpass.service.PromoCodeService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Service
public class OrderCreationTransactionService {

    private final OrderRepository orderRepository;
    private final PromoCodeService promoCodeService;

    public OrderCreationTransactionService(
            OrderRepository orderRepository,
            PromoCodeService promoCodeService
    ) {
        this.orderRepository = orderRepository;
        this.promoCodeService = promoCodeService;
    }

    @Transactional
    public Order createOrder(
            Order order,
            String promoCode,
            String userEmail
    ) {

        BigDecimal subtotal = order.getSubtotalAmount();

        // Save first to obtain the generated order ID.
        // This save participates in the MongoDB transaction.
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(subtotal);
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(Instant.now());

        Order savedOrder = orderRepository.save(order);

        if (promoCode != null && !promoCode.isBlank()) {

            PromoCodeRedemptionResponse redemption =
                    promoCodeService.redeemPromoCode(
                            savedOrder.getEventId(),
                            promoCode,
                            savedOrder.getId(),
                            subtotal,
                            userEmail
                    );

            BigDecimal discount = redemption.discountAmount();

            BigDecimal finalAmount = subtotal
                    .subtract(discount)
                    .max(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);

            savedOrder.setDiscountAmount(discount);
            savedOrder.setPromoCodeId(redemption.promoCodeId());
            savedOrder.setPromoCode(redemption.code());
            savedOrder.setTotalAmount(finalAmount);

            savedOrder = orderRepository.save(savedOrder);
        }

        return savedOrder;
    }
}
