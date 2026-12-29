
package com.showpass.dto.response;

import com.showpass.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public class PaymentResponse {

    private final String id;
    private final String orderId;
    private final String paymentReference;
    private final String gateway;
    private final BigDecimal amount;
    private final String currency;
    private final PaymentStatus status;
    private final String gatewayTransactionId;
    private final String checkoutUrl;
    private final Instant expiresAt;
    private final Instant createdAt;

    public PaymentResponse(
            String id,
            String orderId,
            String paymentReference,
            String gateway,
            BigDecimal amount,
            String currency,
            PaymentStatus status,
            String gatewayTransactionId,
            String checkoutUrl,
            Instant expiresAt,
            Instant createdAt
    ) {
        this.id = id;
        this.orderId = orderId;
        this.paymentReference = paymentReference;
        this.gateway = gateway;
        this.amount = amount;
        this.currency = currency;
        this.status = status;
        this.gatewayTransactionId = gatewayTransactionId;
        this.checkoutUrl = checkoutUrl;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public String getGateway() {
        return gateway;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getGatewayTransactionId() {
        return gatewayTransactionId;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
