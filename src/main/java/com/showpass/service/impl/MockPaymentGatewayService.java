
package com.showpass.service.impl;

import com.showpass.model.Payment;
import com.showpass.service.PaymentGatewayService;
import com.showpass.service.PaymentGatewaySession;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class MockPaymentGatewayService implements PaymentGatewayService {

    @Override
    public PaymentGatewaySession initiatePayment(Payment payment) {

        String transactionId = "MOCK_TXN_" +
                UUID.randomUUID().toString().replace("-", "");

        String checkoutUrl = "http://localhost:3000/mock-payment/" +
                payment.getPaymentReference();

        return new PaymentGatewaySession(
                transactionId,
                checkoutUrl
        );
    }
}
