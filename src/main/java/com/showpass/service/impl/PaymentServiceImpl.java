
package com.showpass.service.impl;

import com.showpass.dto.request.MockPaymentRequest;
import com.showpass.dto.request.PaymentRequest;
import com.showpass.dto.response.PaymentResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Order;
import com.showpass.model.Payment;
import com.showpass.model.Reservation;
import com.showpass.model.User;
import com.showpass.model.enums.OrderStatus;
import com.showpass.model.enums.PaymentStatus;
import com.showpass.model.enums.ReservationStatus;
import com.showpass.repository.OrderRepository;
import com.showpass.repository.PaymentRepository;
import com.showpass.repository.ReservationRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.*;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final long PAYMENT_DURATION_SECONDS = 300;

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final PaymentGatewayService paymentGatewayService;
    private final ReservationRedisService reservationRedisService;
    private final PromoCodeService promoCodeService;
    private final TicketService ticketService;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            ReservationRepository reservationRepository,
            UserRepository userRepository,
            PaymentGatewayService paymentGatewayService,
            ReservationRedisService reservationRedisService, PromoCodeService promoCodeService, TicketService ticketService
    ) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.reservationRepository = reservationRepository;
        this.userRepository = userRepository;
        this.paymentGatewayService = paymentGatewayService;
        this.reservationRedisService = reservationRedisService;
        this.promoCodeService = promoCodeService;
        this.ticketService = ticketService;
    }

    @Override
    public PaymentResponse initiatePayment(
            PaymentRequest request,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        if (!user.isActive()) {
            throw new ForbiddenException("User account is inactive");
        }

        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        if (!order.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to pay for this order"
            );
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BadRequestException(
                    "Only pending orders can be paid"
            );
        }

        if (paymentRepository.findByOrderIdAndStatus(
                order.getId(),
                PaymentStatus.CREATED
        ).isPresent()) {
            throw new BadRequestException(
                    "An active payment already exists for this order"
            );
        }

        Reservation reservation = reservationRepository
                .findById(order.getReservationId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Reservation not found"));

        Instant now = Instant.now();

        if (reservation.getStatus() != ReservationStatus.PROCESSING
                || reservation.getExpiresAt() == null
                || !reservation.getExpiresAt().isAfter(now)) {
            throw new BadRequestException(
                    "Reservation is not available for payment"
            );
        }

        Instant paymentExpiry = now.plus(
                PAYMENT_DURATION_SECONDS,
                ChronoUnit.SECONDS
        );

        if (paymentExpiry.isAfter(reservation.getExpiresAt())) {
            paymentExpiry = reservation.getExpiresAt();
        }

        long claimed = reservationRepository.claimReservationForPayment(
                reservation.getId(),
                user.getId(),
                now,
                paymentExpiry
        );

        if (claimed != 1) {
            throw new BadRequestException(
                    "Reservation could not be claimed for payment"
            );
        }

        Payment payment = new Payment();
        payment.setOrderId(order.getId());
        payment.setUserId(user.getId());
        payment.setPaymentReference(
                "SP_PAY_" + UUID.randomUUID().toString().replace("-", "")
        );
        payment.setGateway("MOCK");
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency(order.getCurrency());
        payment.setStatus(PaymentStatus.CREATED);
        payment.setExpiresAt(paymentExpiry);
        payment.setCreatedAt(now);

        try {
            PaymentGatewaySession session =
                    paymentGatewayService.initiatePayment(payment);

            payment.setGatewayTransactionId(
                    session.gatewayTransactionId()
            );
            payment.setCheckoutUrl(session.checkoutUrl());

            Payment savedPayment = paymentRepository.save(payment);

            return toResponse(savedPayment);

        } catch (RuntimeException exception) {
            reservationRepository.resetPaymentPendingReservation(
                    reservation.getId(),
                    user.getId(),
                    reservation.getExpiresAt()
            );
            throw exception;
        }
    }

    @Override
    public PaymentResponse getPaymentById(
            String paymentId,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        if (!payment.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to access this payment"
            );
        }

        return toResponse(payment);
    }

    @Override
    public PaymentResponse getPaymentByReference(
            String paymentReference,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        Payment payment = paymentRepository
                .findByPaymentReference(paymentReference)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        if (!payment.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to access this payment"
            );
        }

        return toResponse(payment);
    }


    @Override
    public PaymentResponse processMockPayment(
            String paymentReference,
            MockPaymentRequest request,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        Payment payment = paymentRepository
                .findByPaymentReference(paymentReference)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        if (!payment.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to process this payment"
            );
        }

        // A repeated successful callback is harmless.
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return toResponse(payment);
        }

        if (payment.getStatus() != PaymentStatus.CREATED) {
            throw new BadRequestException(
                    "Payment cannot be processed in its current status"
            );
        }

        Instant now = Instant.now();

        if (payment.getExpiresAt() == null
                || !payment.getExpiresAt().isAfter(now)) {

            long expired = paymentRepository.claimPaymentExpiry(
                    payment.getId(),
                    now
            );

            if (expired == 1) {
                completeExpiredPayment(payment);
            }

            throw new BadRequestException("Payment has expired");
        }

        if (Boolean.TRUE.equals(request.getSuccess())) {
            return settleSuccessfulPayment(payment);
        }

        return processFailedPayment(payment, request.getFailureReason());
    }

    public void recoverPendingExpiry(String paymentId) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        if (payment.getStatus() != PaymentStatus.EXPIRY_PENDING) {
            return;
        }

        completeExpiredPayment(payment);
    }

    private void completeExpiredPayment(Payment payment) {

        Order order = orderRepository.findById(payment.getOrderId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        Reservation reservation = reservationRepository
                .findById(order.getReservationId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Reservation not found"));

        // Queue inventory release if it hasn't already been queued.
        if (reservation.getStatus() == ReservationStatus.PAYMENT_PENDING) {

            long claimed = reservationRepository.markPaymentExpiryPending(
                    reservation.getId(),
                    Instant.now()
            );

            if (claimed != 1) {
                throw new BadRequestException(
                        "Reservation expiry could not be claimed"
                );
            }

        } else if (reservation.getStatus() != ReservationStatus.EXPIRY_PENDING
                && reservation.getStatus() != ReservationStatus.EXPIRED) {

            throw new BadRequestException(
                    "Reservation is not in a valid expiry state"
            );
        }

        // Expire the order if it is still pending.
        if (order.getStatus() == OrderStatus.PENDING) {
            orderRepository.markOrderExpired(order.getId());
        }

        // Release promo redemption and restore usage counters.
        promoCodeService.releasePromoCodeRedemption(order.getId());

        // Complete payment expiry after cleanup has been queued.
        paymentRepository.completePaymentExpiry(payment.getId());
    }


    private PaymentResponse settleSuccessfulPayment(Payment payment) {

        long claimed = paymentRepository.claimPaymentSettlement(
                payment.getId(),
                Instant.now(),
                payment.getGatewayTransactionId()
        );

        if (claimed != 1) {
            throw new BadRequestException(
                    "Payment settlement could not be claimed"
            );
        }

        return completeSuccessfulSettlement(payment);
    }

    private PaymentResponse completeSuccessfulSettlement(Payment payment) {

        Order order = orderRepository.findById(payment.getOrderId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        Reservation reservation = reservationRepository
                .findById(order.getReservationId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Reservation not found"));

        // Retry-safe: Redis returns success if already confirmed.
        if (reservation.getStatus() == ReservationStatus.PAYMENT_PENDING) {

            boolean confirmed = reservationRedisService.confirmReservation(
                    reservation.getId()
            );

            if (!confirmed) {
                throw new BadRequestException(
                        "Inventory confirmation failed; settlement requires recovery"
                );
            }

            long reservationUpdated =
                    reservationRepository.markPaymentReservationConfirmed(
                            reservation.getId()
                    );

            if (reservationUpdated != 1) {
                throw new BadRequestException(
                        "Reservation confirmation requires recovery"
                );
            }

        } else if (reservation.getStatus() != ReservationStatus.CONFIRMED) {

            throw new BadRequestException(
                    "Reservation is not in a valid settlement state"
            );
        }

        // Confirm the order, or recognise an earlier successful update.
        if (order.getStatus() == OrderStatus.PENDING) {

            long orderUpdated = orderRepository.markOrderConfirmed(
                    order.getId(),
                    payment.getId()
            );

            if (orderUpdated != 1) {
                throw new BadRequestException(
                        "Order confirmation requires recovery"
                );
            }

        } else if (order.getStatus() != OrderStatus.CONFIRMED) {

            throw new BadRequestException(
                    "Order is not in a valid settlement state"
            );
        }

        // Issue tickets only after reservation and order confirmation.
        // This must succeed before payment settlement is completed.
        ticketService.issueTickets(order.getId());

        // Complete payment only after tickets are issued.
        paymentRepository.completePaymentSettlement(payment.getId());

        Payment updatedPayment = paymentRepository.findById(payment.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        return toResponse(updatedPayment);
    }


    public void recoverPendingSettlement(String paymentId) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        if (payment.getStatus() != PaymentStatus.SETTLEMENT_PENDING) {
            return;
        }

        completeSuccessfulSettlement(payment);
    }

    public void recoverPendingFailure(String paymentId) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        if (payment.getStatus() != PaymentStatus.FAILURE_PENDING) {
            return;
        }

        completeFailedPayment(payment);
    }



    private PaymentResponse processFailedPayment(
            Payment payment,
            String failureReason
    ) {
        long claimed = paymentRepository.claimPaymentFailure(
                payment.getId(),
                Instant.now(),
                failureReason == null || failureReason.isBlank()
                        ? "Mock payment failed"
                        : failureReason
        );

        if (claimed != 1) {
            Payment latest = paymentRepository.findById(payment.getId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Payment not found"));

            if (latest.getStatus() == PaymentStatus.FAILED) {
                return toResponse(latest);
            }

            throw new BadRequestException(
                    "Payment failure could not be claimed"
            );
        }

        return completeFailedPayment(payment);
    }


    private PaymentResponse completeFailedPayment(Payment payment) {

        Order order = orderRepository.findById(payment.getOrderId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        Reservation reservation = reservationRepository
                .findById(order.getReservationId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Reservation not found"));

        // Queue reservation inventory release.
        long releaseClaimed =
                reservationRepository.markPaymentReleasePending(
                        reservation.getId()
                );

        if (releaseClaimed != 1
                && reservation.getStatus() != ReservationStatus.EXPIRY_PENDING
                && reservation.getStatus() != ReservationStatus.EXPIRED) {
            throw new BadRequestException(
                    "Reservation release could not be claimed"
            );
        }

        // Cancel the pending order.
        if (order.getStatus() == OrderStatus.PENDING) {
            orderRepository.markOrderCancelled(order.getId());
        }

        // Release promo redemption and restore usage counters.
        promoCodeService.releasePromoCodeRedemption(order.getId());

        // Finalise payment failure after cleanup is queued.
        paymentRepository.completePaymentFailure(payment.getId());

        Payment updatedPayment = paymentRepository.findById(payment.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment not found"));

        return toResponse(updatedPayment);
    }



    private User getUserByEmail(String email) {

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));
    }

    private String getReservationId(String orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        return order.getReservationId();
    }

    private PaymentResponse toResponse(Payment payment) {

        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getPaymentReference(),
                payment.getGateway(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getGatewayTransactionId(),
                payment.getCheckoutUrl(),
                payment.getExpiresAt(),
                payment.getCreatedAt()
        );
    }

}
