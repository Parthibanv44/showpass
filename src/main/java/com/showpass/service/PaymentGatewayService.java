
package com.showpass.service;

import com.showpass.model.Payment;

public interface PaymentGatewayService {

    PaymentGatewaySession initiatePayment(Payment payment);
}
