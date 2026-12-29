
package com.showpass.service;

import com.showpass.dto.request.MockPaymentRequest;
import com.showpass.dto.request.PaymentRequest;
import com.showpass.dto.response.PaymentResponse;

public interface PaymentService {

    PaymentResponse initiatePayment(
            PaymentRequest request,
            String userEmail
    );

    PaymentResponse getPaymentById(
            String paymentId,
            String userEmail
    );

    PaymentResponse getPaymentByReference(
            String paymentReference,
            String userEmail
    );

    PaymentResponse processMockPayment(
            String paymentReference,
            MockPaymentRequest request,
            String userEmail
    );
}
