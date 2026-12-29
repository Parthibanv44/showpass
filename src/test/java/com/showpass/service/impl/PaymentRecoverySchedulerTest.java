
package com.showpass.service.impl;

import com.showpass.model.Payment;
import com.showpass.model.enums.PaymentStatus;
import com.showpass.repository.PaymentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentRecoverySchedulerTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentServiceImpl paymentService;

    @InjectMocks
    private PaymentRecoveryScheduler scheduler;

    private Payment payment;

    @BeforeEach
    void setUp() {
        payment = new Payment();
        payment.setId("payment-123");
    }

    @Test
    void shouldRecoverPendingSettlement() {

        when(paymentRepository.findByStatus(
                PaymentStatus.SETTLEMENT_PENDING
        )).thenReturn(List.of(payment));

        when(paymentRepository.findByStatus(
                PaymentStatus.FAILURE_PENDING
        )).thenReturn(List.of());

        when(paymentRepository.findByStatus(
                PaymentStatus.EXPIRY_PENDING
        )).thenReturn(List.of());

        scheduler.recoverPendingPayments();

        verify(paymentService)
                .recoverPendingSettlement("payment-123");

        verify(paymentService, never())
                .recoverPendingFailure(anyString());

        verify(paymentService, never())
                .recoverPendingExpiry(anyString());
    }

    @Test
    void shouldRecoverPendingFailure() {

        when(paymentRepository.findByStatus(
                PaymentStatus.SETTLEMENT_PENDING
        )).thenReturn(List.of());

        when(paymentRepository.findByStatus(
                PaymentStatus.FAILURE_PENDING
        )).thenReturn(List.of(payment));

        when(paymentRepository.findByStatus(
                PaymentStatus.EXPIRY_PENDING
        )).thenReturn(List.of());

        scheduler.recoverPendingPayments();

        verify(paymentService)
                .recoverPendingFailure("payment-123");
    }

    @Test
    void shouldRecoverPendingExpiry() {

        when(paymentRepository.findByStatus(
                PaymentStatus.SETTLEMENT_PENDING
        )).thenReturn(List.of());

        when(paymentRepository.findByStatus(
                PaymentStatus.FAILURE_PENDING
        )).thenReturn(List.of());

        when(paymentRepository.findByStatus(
                PaymentStatus.EXPIRY_PENDING
        )).thenReturn(List.of(payment));

        scheduler.recoverPendingPayments();

        verify(paymentService)
                .recoverPendingExpiry("payment-123");
    }

    @Test
    void shouldContinueProcessingWhenOnePaymentRecoveryFails() {

        Payment secondPayment = new Payment();
        secondPayment.setId("payment-456");

        when(paymentRepository.findByStatus(
                PaymentStatus.SETTLEMENT_PENDING
        )).thenReturn(List.of(payment, secondPayment));

        when(paymentRepository.findByStatus(
                PaymentStatus.FAILURE_PENDING
        )).thenReturn(List.of());

        when(paymentRepository.findByStatus(
                PaymentStatus.EXPIRY_PENDING
        )).thenReturn(List.of());

        doThrow(new RuntimeException("Temporary database error"))
                .when(paymentService)
                .recoverPendingSettlement("payment-123");

        scheduler.recoverPendingPayments();

        verify(paymentService)
                .recoverPendingSettlement("payment-123");

        verify(paymentService)
                .recoverPendingSettlement("payment-456");
    }
}
