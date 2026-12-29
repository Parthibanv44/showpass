
package com.showpass.dto.response;

import com.showpass.model.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

public class OrderResponse {

    private final String id;
    private final String reservationId;
    private final String userId;
    private final String eventId;
    private final String ticketTypeId;
    private final int quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal subtotalAmount;
    private final BigDecimal discountAmount;
    private final String promoCodeId;
    private final String promoCode;
    private final BigDecimal totalAmount;
    private final String currency;
    private final OrderStatus status;
    private final String paymentId;
    private final Instant createdAt;

    public OrderResponse(
            String id,
            String reservationId,
            String userId,
            String eventId,
            String ticketTypeId,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            String promoCodeId,
            String promoCode,
            BigDecimal totalAmount,
            String currency,
            OrderStatus status,
            String paymentId,
            Instant createdAt
    ) {
        this.id = id;
        this.reservationId = reservationId;
        this.userId = userId;
        this.eventId = eventId;
        this.ticketTypeId = ticketTypeId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.subtotalAmount = subtotalAmount;
        this.discountAmount = discountAmount;
        this.promoCodeId = promoCodeId;
        this.promoCode = promoCode;
        this.totalAmount = totalAmount;
        this.currency = currency;
        this.status = status;
        this.paymentId = paymentId;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getUserId() {
        return userId;
    }

    public String getEventId() {
        return eventId;
    }

    public String getTicketTypeId() {
        return ticketTypeId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getSubtotalAmount() {
        return subtotalAmount;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public String getPromoCodeId() {
        return promoCodeId;
    }

    public String getPromoCode() {
        return promoCode;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
