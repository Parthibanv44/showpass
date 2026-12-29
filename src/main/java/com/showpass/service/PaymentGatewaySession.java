
package com.showpass.service;

public record PaymentGatewaySession(
        String gatewayTransactionId,
        String checkoutUrl
) {
}
