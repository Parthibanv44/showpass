
package com.showpass.service.impl;

import com.showpass.model.Payment;
import com.showpass.model.enums.PaymentStatus;
import com.showpass.repository.PaymentRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PaymentRecoveryScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentRecoveryScheduler.class);

    private final PaymentRepository paymentRepository;
    private final PaymentServiceImpl paymentService;

    public PaymentRecoveryScheduler(
            PaymentRepository paymentRepository,
            PaymentServiceImpl paymentService
    ) {
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
    }

    @Scheduled(fixedDelay = 5000)
    public void recoverPendingPayments() {

        recoverByStatus(PaymentStatus.SETTLEMENT_PENDING, 1);
        recoverByStatus(PaymentStatus.FAILURE_PENDING, 2);
        recoverByStatus(PaymentStatus.EXPIRY_PENDING, 3);
    }

    private void recoverByStatus(
            PaymentStatus status,
            int recoveryType
    ) {
        List<Payment> payments =
                paymentRepository.findByStatus(status);

        for (Payment payment : payments) {

            try {
                switch (recoveryType) {

                    case 1 ->
                            paymentService.recoverPendingSettlement(
                                    payment.getId()
                            );

                    case 2 ->
                            paymentService.recoverPendingFailure(
                                    payment.getId()
                            );

                    case 3 ->
                            paymentService.recoverPendingExpiry(
                                    payment.getId()
                            );

                    default ->
                            throw new IllegalArgumentException(
                                    "Unknown recovery type"
                            );
                }

                log.info(
                        "Recovered payment {} from state {}",
                        payment.getId(),
                        status
                );

            } catch (RuntimeException exception) {
                log.error(
                        "Payment recovery failed for {}. It will be retried.",
                        payment.getId(),
                        exception
                );
            }
        }
    }
}
