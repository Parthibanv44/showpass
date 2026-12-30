
package com.showpass.service.impl;

import com.showpass.dto.request.MockPaymentRequest;
import com.showpass.dto.request.PaymentRequest;
import com.showpass.dto.response.PaymentResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.*;
import com.showpass.model.enums.*;
import com.showpass.repository.*;
import com.showpass.service.PaymentGatewayService;
import com.showpass.service.PaymentGatewaySession;

import com.showpass.service.PromoCodeService;
import com.showpass.service.TicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentGatewayService paymentGatewayService;

    @Mock
    private ReservationRedisService reservationRedisService;

    @Mock
    private PromoCodeService promoCodeService;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    @Mock
    private TicketService ticketService;

    private User user;
    private Order order;
    private Reservation reservation;
    private Payment payment;

    @BeforeEach
    void setUp() {

        user = new User();
        user.setId("user-123");
        user.setEmail("customer@example.com");
        user.setActive(true);

        order = new Order();
        order.setId("order-123");
        order.setUserId("user-123");
        order.setReservationId("reservation-123");
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(new BigDecimal("1998.00"));
        order.setCurrency("INR");

        reservation = new Reservation();
        reservation.setId("reservation-123");
        reservation.setUserId("user-123");
        reservation.setStatus(ReservationStatus.PAYMENT_PENDING);
        reservation.setExpiresAt(Instant.now().plusSeconds(300));

        payment = new Payment();
        payment.setId("payment-123");
        payment.setOrderId("order-123");
        payment.setUserId("user-123");
        payment.setPaymentReference("SP_PAY_TEST123");
        payment.setGateway("MOCK");
        payment.setAmount(new BigDecimal("1998.00"));
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.CREATED);
        payment.setGatewayTransactionId("MOCK_TXN_123");
        payment.setExpiresAt(Instant.now().plusSeconds(300));
        payment.setCreatedAt(Instant.now());
    }

    private void mockUser() {
        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(user));
    }


    @Test
    void getPaymentById_shouldReturnPaymentForOwner() {

        mockUser();

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        var response = paymentService.getPaymentById(
                "payment-123",
                "customer@example.com"
        );

        assertEquals("payment-123", response.getId());
        assertEquals("order-123", response.getOrderId());

        verify(paymentRepository).findById("payment-123");
    }

    @Test
    void getPaymentById_shouldRejectAnotherUser() {

        mockUser();

        payment.setUserId("another-user");

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                ForbiddenException.class,
                () -> paymentService.getPaymentById(
                        "payment-123",
                        "customer@example.com"
                )
        );
    }

    @Test
    void getPaymentByReference_shouldReturnPayment() {

        mockUser();

        when(paymentRepository.findByPaymentReference(
                "SP_PAY_TEST123"
        )).thenReturn(Optional.of(payment));

        var response = paymentService.getPaymentByReference(
                "SP_PAY_TEST123",
                "customer@example.com"
        );

        assertEquals("SP_PAY_TEST123", response.getPaymentReference());
        assertEquals(PaymentStatus.CREATED, response.getStatus());
    }

    @Test
    void getPaymentByReference_shouldRejectAnotherUser() {

        mockUser();

        payment.setUserId("another-user");

        when(paymentRepository.findByPaymentReference(
                "SP_PAY_TEST123"
        )).thenReturn(Optional.of(payment));

        assertThrows(
                ForbiddenException.class,
                () -> paymentService.getPaymentByReference(
                        "SP_PAY_TEST123",
                        "customer@example.com"
                )
        );
    }


    @Test
    void processMockPayment_shouldSettleSuccessfulPayment() {

        mockUser();

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(true);

        when(paymentRepository.findByPaymentReference(
                "SP_PAY_TEST123"
        )).thenReturn(Optional.of(payment));

        when(paymentRepository.claimPaymentSettlement(
                eq("payment-123"),
                any(Instant.class),
                eq("MOCK_TXN_123")
        )).thenReturn(1L);

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRedisService.confirmReservation("reservation-123"))
                .thenReturn(true);

        when(reservationRepository.markPaymentReservationConfirmed(
                "reservation-123"
        )).thenReturn(1L);

        when(orderRepository.markOrderConfirmed(
                "order-123",
                "payment-123"
        )).thenReturn(1L);

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.processMockPayment(
                "SP_PAY_TEST123",
                request,
                "customer@example.com"
        );

        assertNotNull(response);
        assertEquals("payment-123", response.getId());

        verify(paymentRepository).claimPaymentSettlement(
                eq("payment-123"),
                any(Instant.class),
                eq("MOCK_TXN_123")
        );

        verify(reservationRedisService)
                .confirmReservation("reservation-123");

        verify(orderRepository).markOrderConfirmed(
                "order-123",
                "payment-123"
        );

        verify(paymentRepository)
                .completePaymentSettlement("payment-123");

        verify(promoCodeService, never())
                .releasePromoCodeRedemption(anyString());

        verify(ticketService, times(1))
                .issueTickets(order.getId());
    }


    @Test
    void processMockPayment_shouldHandleFailedPayment() {

        mockUser();

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(false);
        request.setFailureReason("Insufficient funds");

        payment.setStatus(PaymentStatus.CREATED);

        when(paymentRepository.findByPaymentReference(
                "SP_PAY_TEST123"
        )).thenReturn(Optional.of(payment));

        when(paymentRepository.claimPaymentFailure(
                eq("payment-123"),
                any(Instant.class),
                eq("Insufficient funds")
        )).thenReturn(1L);

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.markPaymentReleasePending(
                "reservation-123"
        )).thenReturn(1L);

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.processMockPayment(
                "SP_PAY_TEST123",
                request,
                "customer@example.com"
        );

        assertNotNull(response);
        assertEquals("payment-123", response.getId());

        verify(paymentRepository).claimPaymentFailure(
                eq("payment-123"),
                any(Instant.class),
                eq("Insufficient funds")
        );

        verify(reservationRepository)
                .markPaymentReleasePending("reservation-123");

        verify(orderRepository)
                .markOrderCancelled("order-123");

        verify(paymentRepository)
                .completePaymentFailure("payment-123");

        verify(promoCodeService, times(1))
                .releasePromoCodeRedemption(order.getId());

        verify(ticketService, never())
                .issueTickets(anyString());
    }


    @Test
    void processMockPayment_shouldExpirePayment() {

        mockUser();

        payment.setExpiresAt(Instant.now().minusSeconds(60));

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(true);

        when(paymentRepository.findByPaymentReference(
                "SP_PAY_TEST123"
        )).thenReturn(Optional.of(payment));

        when(paymentRepository.claimPaymentExpiry(
                eq("payment-123"),
                any(Instant.class)
        )).thenReturn(1L);

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.markPaymentExpiryPending(
                eq("reservation-123"),
                any(Instant.class)
        )).thenReturn(1L);

        assertThrows(
                BadRequestException.class,
                () -> paymentService.processMockPayment(
                        "SP_PAY_TEST123",
                        request,
                        "customer@example.com"
                )
        );

        verify(paymentRepository).claimPaymentExpiry(
                eq("payment-123"),
                any(Instant.class)
        );

        verify(orderRepository).markOrderExpired("order-123");

        verify(paymentRepository)
                .completePaymentExpiry("payment-123");

        verify(promoCodeService, times(1))
                .releasePromoCodeRedemption(order.getId());
    }



    @Test
    void processMockPayment_shouldHandleDuplicateSuccessfulCallbackIdempotently() {

        mockUser();

        payment.setStatus(PaymentStatus.SUCCESS);

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(true);

        when(paymentRepository.findByPaymentReference(
                "SP_PAY_TEST123"
        )).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.processMockPayment(
                "SP_PAY_TEST123",
                request,
                "customer@example.com"
        );

        assertNotNull(response);
        assertEquals("payment-123", response.getId());
        assertEquals(PaymentStatus.SUCCESS, response.getStatus());

        verify(paymentRepository, never())
                .claimPaymentSettlement(
                        anyString(),
                        any(Instant.class),
                        anyString()
                );

        verifyNoInteractions(reservationRedisService);

        verify(orderRepository, never())
                .markOrderConfirmed(anyString(), anyString());
    }


    @Test
    void initiatePayment_shouldCreatePaymentSuccessfully() {

        mockUser();

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("order-123");

        order.setStatus(OrderStatus.PENDING);

        reservation.setStatus(ReservationStatus.PROCESSING);
        reservation.setExpiresAt(Instant.now().plusSeconds(600));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdAndStatus(
                "order-123",
                PaymentStatus.CREATED
        )).thenReturn(Optional.empty());

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.claimReservationForPayment(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(1L);

        when(paymentGatewayService.initiatePayment(any(Payment.class)))
                .thenReturn(new PaymentGatewaySession(
                        "MOCK_TXN_123",
                        "http://localhost:3000/mock-checkout/SP_PAY_TEST123"
                ));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> {
                    Payment saved = invocation.getArgument(0);
                    saved.setId("payment-123");
                    return saved;
                });

        PaymentResponse response = paymentService.initiatePayment(
                request,
                "customer@example.com"
        );

        assertNotNull(response);
        assertEquals("payment-123", response.getId());
        assertEquals("order-123", response.getOrderId());
        assertEquals(PaymentStatus.CREATED, response.getStatus());
        assertEquals(new BigDecimal("1998.00"), response.getAmount());
        assertEquals("MOCK_TXN_123", response.getGatewayTransactionId());

        verify(reservationRepository).claimReservationForPayment(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class),
                any(Instant.class)
        );

        verify(paymentGatewayService).initiatePayment(any(Payment.class));
        verify(paymentRepository).save(any(Payment.class));
    }


    @Test
    void initiatePayment_shouldRejectExistingActivePayment() {

        mockUser();

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("order-123");

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdAndStatus(
                "order-123",
                PaymentStatus.CREATED
        )).thenReturn(Optional.of(payment));

        assertThrows(
                BadRequestException.class,
                () -> paymentService.initiatePayment(
                        request,
                        "customer@example.com"
                )
        );

        verifyNoInteractions(paymentGatewayService);
        verify(reservationRepository, never())
                .claimReservationForPayment(
                        anyString(),
                        anyString(),
                        any(Instant.class),
                        any(Instant.class)
                );

        verify(paymentRepository, never()).save(any(Payment.class));
    }


    @Test
    void initiatePayment_shouldRollbackReservationWhenGatewayFails() {

        mockUser();

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("order-123");

        reservation.setStatus(ReservationStatus.PROCESSING);
        reservation.setExpiresAt(Instant.now().plusSeconds(600));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdAndStatus(
                "order-123",
                PaymentStatus.CREATED
        )).thenReturn(Optional.empty());

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.claimReservationForPayment(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(1L);

        when(paymentGatewayService.initiatePayment(any(Payment.class)))
                .thenThrow(new RuntimeException("Gateway unavailable"));

        assertThrows(
                RuntimeException.class,
                () -> paymentService.initiatePayment(
                        request,
                        "customer@example.com"
                )
        );

        verify(reservationRepository).resetPaymentPendingReservation(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class)
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }


    @Test
    void initiatePayment_shouldRejectInactiveUser() {

        user.setActive(false);

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(user));

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("order-123");

        assertThrows(
                ForbiddenException.class,
                () -> paymentService.initiatePayment(
                        request,
                        "customer@example.com"
                )
        );

        verifyNoInteractions(orderRepository);
        verifyNoInteractions(paymentRepository);
        verifyNoInteractions(paymentGatewayService);
    }


    @Test
    void initiatePayment_shouldRejectNonPendingOrder() {

        mockUser();

        order.setStatus(OrderStatus.CONFIRMED);

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("order-123");

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        assertThrows(
                BadRequestException.class,
                () -> paymentService.initiatePayment(
                        request,
                        "customer@example.com"
                )
        );

        verifyNoInteractions(paymentGatewayService);

        verify(reservationRepository, never())
                .claimReservationForPayment(
                        anyString(),
                        anyString(),
                        any(Instant.class),
                        any(Instant.class)
                );
    }


    @Test
    void initiatePayment_shouldRejectUnavailableReservation() {

        mockUser();

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("order-123");

        reservation.setStatus(ReservationStatus.EXPIRED);

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdAndStatus(
                "order-123",
                PaymentStatus.CREATED
        )).thenReturn(Optional.empty());

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        assertThrows(
                BadRequestException.class,
                () -> paymentService.initiatePayment(
                        request,
                        "customer@example.com"
                )
        );

        verifyNoInteractions(paymentGatewayService);

        verify(reservationRepository, never())
                .claimReservationForPayment(
                        anyString(),
                        anyString(),
                        any(Instant.class),
                        any(Instant.class)
                );

        verify(paymentRepository, never()).save(any(Payment.class));
    }


    @Test
    void initiatePayment_shouldRejectUnknownOrder() {

        mockUser();

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("unknown-order");

        when(orderRepository.findById("unknown-order"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.initiatePayment(
                        request,
                        "customer@example.com"
                )
        );

        verifyNoInteractions(paymentGatewayService);
        verifyNoInteractions(reservationRepository);

        verify(paymentRepository, never()).save(any(Payment.class));
    }


    @Test
    void initiatePayment_shouldRejectUnknownReservation() {

        mockUser();

        PaymentRequest request = new PaymentRequest();
        request.setOrderId("order-123");

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdAndStatus(
                "order-123",
                PaymentStatus.CREATED
        )).thenReturn(Optional.empty());

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.initiatePayment(
                        request,
                        "customer@example.com"
                )
        );

        verifyNoInteractions(paymentGatewayService);

        verify(reservationRepository, never())
                .claimReservationForPayment(
                        anyString(),
                        anyString(),
                        any(Instant.class),
                        any(Instant.class)
                );

        verify(paymentRepository, never()).save(any(Payment.class));
    }


    @Test
    void recoverPendingSettlement_shouldCompleteSettlement() {

        payment.setStatus(PaymentStatus.SETTLEMENT_PENDING);

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRedisService.confirmReservation("reservation-123"))
                .thenReturn(true);

        when(reservationRepository.markPaymentReservationConfirmed(
                "reservation-123"
        )).thenReturn(1L);

        when(orderRepository.markOrderConfirmed(
                "order-123",
                "payment-123"
        )).thenReturn(1L);

        when(paymentRepository.completePaymentSettlement(
                "payment-123"
        )).thenReturn(1L);

        paymentService.recoverPendingSettlement("payment-123");

        verify(reservationRedisService)
                .confirmReservation("reservation-123");

        verify(reservationRepository)
                .markPaymentReservationConfirmed("reservation-123");

        verify(orderRepository)
                .markOrderConfirmed("order-123", "payment-123");

        verify(paymentRepository)
                .completePaymentSettlement("payment-123");

        verify(ticketService, times(1))
                .issueTickets("order-123");
    }


    @Test
    void recoverPendingFailure_shouldCompleteFailureCleanup() {

        payment.setStatus(PaymentStatus.FAILURE_PENDING);
        payment.setFailureReason("Insufficient funds");

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.markPaymentReleasePending(
                "reservation-123"
        )).thenReturn(1L);

        when(orderRepository.markOrderCancelled("order-123"))
                .thenReturn(1L);

        when(paymentRepository.completePaymentFailure("payment-123"))
                .thenReturn(1L);

        paymentService.recoverPendingFailure("payment-123");

        verify(reservationRepository)
                .markPaymentReleasePending("reservation-123");

        verify(orderRepository)
                .markOrderCancelled("order-123");

        verify(paymentRepository)
                .completePaymentFailure("payment-123");

        verify(promoCodeService, times(1))
                .releasePromoCodeRedemption(order.getId());
    }

    @Test
    void recoverPendingExpiry_shouldExpirePaymentOrderAndQueueReservationRelease() {

        Payment payment = new Payment();
        payment.setId("payment-123");
        payment.setOrderId("order-123");
        payment.setStatus(PaymentStatus.EXPIRY_PENDING);

        Order order = new Order();
        order.setId("order-123");
        order.setReservationId("reservation-123");
        order.setStatus(OrderStatus.PENDING);

        Reservation reservation = new Reservation();
        reservation.setId("reservation-123");
        reservation.setStatus(ReservationStatus.PAYMENT_PENDING);

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.markPaymentExpiryPending(
                eq("reservation-123"),
                any(Instant.class)
        )).thenReturn(1L);

        when(orderRepository.markOrderExpired("order-123"))
                .thenReturn(1L);

        when(paymentRepository.completePaymentExpiry("payment-123"))
                .thenReturn(1L);

        paymentService.recoverPendingExpiry("payment-123");

        verify(reservationRepository).markPaymentExpiryPending(
                eq("reservation-123"),
                any(Instant.class)
        );

        verify(orderRepository).markOrderExpired("order-123");

        verify(paymentRepository).completePaymentExpiry("payment-123");
    }

    @Test
    void recoverPendingExpiry_shouldNotClaimReservationAgainWhenAlreadyPending() {

        Payment payment = new Payment();
        payment.setId("payment-123");
        payment.setOrderId("order-123");
        payment.setStatus(PaymentStatus.EXPIRY_PENDING);

        Order order = new Order();
        order.setId("order-123");
        order.setReservationId("reservation-123");
        order.setStatus(OrderStatus.PENDING);

        Reservation reservation = new Reservation();
        reservation.setId("reservation-123");
        reservation.setStatus(ReservationStatus.EXPIRY_PENDING);

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(orderRepository.markOrderExpired("order-123"))
                .thenReturn(1L);

        when(paymentRepository.completePaymentExpiry("payment-123"))
                .thenReturn(1L);

        paymentService.recoverPendingExpiry("payment-123");

        verify(reservationRepository, never())
                .markPaymentExpiryPending(
                        anyString(),
                        any(Instant.class)
                );

        verify(orderRepository).markOrderExpired("order-123");

        verify(paymentRepository).completePaymentExpiry("payment-123");
    }

    @Test
    void processMockPayment_shouldKeepSettlementPendingWhenTicketIssuanceFails() {

        mockUser();

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(true);

        when(paymentRepository.findByPaymentReference("SP_PAY_TEST123"))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.claimPaymentSettlement(
                eq("payment-123"),
                any(Instant.class),
                eq("MOCK_TXN_123")
        )).thenReturn(1L);

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRedisService.confirmReservation("reservation-123"))
                .thenReturn(true);

        when(reservationRepository.markPaymentReservationConfirmed(
                "reservation-123"
        )).thenReturn(1L);

        when(orderRepository.markOrderConfirmed(
                "order-123",
                "payment-123"
        )).thenReturn(1L);

        when(ticketService.issueTickets("order-123"))
                .thenThrow(new RuntimeException("Temporary ticket issuance failure"));

        assertThrows(
                RuntimeException.class,
                () -> paymentService.processMockPayment(
                        "SP_PAY_TEST123",
                        request,
                        "customer@example.com"
                )
        );

        verify(ticketService).issueTickets("order-123");

        verify(paymentRepository, never())
                .completePaymentSettlement("payment-123");
    }

    @Test
    void processMockPayment_shouldKeepSettlementPendingWhenRedisConfirmationFails() {

        mockUser();

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(true);

        when(paymentRepository.findByPaymentReference("SP_PAY_TEST123"))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.claimPaymentSettlement(
                eq("payment-123"),
                any(Instant.class),
                eq("MOCK_TXN_123")
        )).thenReturn(1L);

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRedisService.confirmReservation("reservation-123"))
                .thenReturn(false);

        assertThrows(
                BadRequestException.class,
                () -> paymentService.processMockPayment(
                        "SP_PAY_TEST123",
                        request,
                        "customer@example.com"
                )
        );

        verify(reservationRedisService)
                .confirmReservation("reservation-123");

        // Order must not be confirmed.
        verify(orderRepository, never())
                .markOrderConfirmed(anyString(), anyString());

        // Tickets must not be issued.
        verify(ticketService, never())
                .issueTickets(anyString());

        // Payment settlement must remain pending for recovery.
        verify(paymentRepository, never())
                .completePaymentSettlement("payment-123");
    }

    @Test
    void processMockPayment_shouldKeepSettlementPendingWhenMongoConfirmationFails() {

        mockUser();

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(true);

        when(paymentRepository.findByPaymentReference("SP_PAY_TEST123"))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.claimPaymentSettlement(
                eq("payment-123"),
                any(Instant.class),
                eq("MOCK_TXN_123")
        )).thenReturn(1L);

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRedisService.confirmReservation("reservation-123"))
                .thenReturn(true);

        when(reservationRepository.markPaymentReservationConfirmed("reservation-123"))
                .thenReturn(0L);

        assertThrows(
                BadRequestException.class,
                () -> paymentService.processMockPayment(
                        "SP_PAY_TEST123",
                        request,
                        "customer@example.com"
                )
        );

        verify(reservationRedisService).confirmReservation("reservation-123");

        verify(reservationRepository)
                .markPaymentReservationConfirmed("reservation-123");

        verify(orderRepository, never())
                .markOrderConfirmed(anyString(), anyString());

        verify(ticketService, never()).issueTickets(anyString());

        verify(paymentRepository, never())
                .completePaymentSettlement("payment-123");
    }

    @Test
    void recoverPendingSettlement_shouldRetryOrderConfirmationAfterFailure() {

        payment.setStatus(PaymentStatus.SETTLEMENT_PENDING);

        when(paymentRepository.findById("payment-123"))
                .thenReturn(Optional.of(payment));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRedisService.confirmReservation("reservation-123"))
                .thenReturn(true);

        when(reservationRepository.markPaymentReservationConfirmed(
                "reservation-123"
        )).thenAnswer(invocation -> {
            reservation.setStatus(ReservationStatus.CONFIRMED);
            return 1L;
        });

        when(orderRepository.markOrderConfirmed(
                "order-123",
                "payment-123"
        )).thenReturn(0L, 1L);

        when(paymentRepository.completePaymentSettlement("payment-123"))
                .thenReturn(1L);

        // First recovery attempt: order confirmation fails.
        assertThrows(
                BadRequestException.class,
                () -> paymentService.recoverPendingSettlement("payment-123")
        );

        verify(ticketService, never()).issueTickets(anyString());

        // Second recovery attempt: order confirmation succeeds.
        paymentService.recoverPendingSettlement("payment-123");

        verify(orderRepository, times(2))
                .markOrderConfirmed("order-123", "payment-123");

        // Redis confirmation should not be repeated after MongoDB confirms reservation.
        verify(reservationRedisService, times(1))
                .confirmReservation("reservation-123");

        verify(ticketService, times(1))
                .issueTickets("order-123");

        verify(paymentRepository, times(1))
                .completePaymentSettlement("payment-123");
    }

    @Test
    void processMockPayment_shouldRejectDuplicateCallbackWhileSettlementIsPending() {

        mockUser();

        MockPaymentRequest request = new MockPaymentRequest();
        request.setSuccess(true);

        Payment pendingPayment = new Payment();
        pendingPayment.setId("payment-123");
        pendingPayment.setOrderId("order-123");
        pendingPayment.setUserId("user-123");
        pendingPayment.setPaymentReference("SP_PAY_TEST123");
        pendingPayment.setStatus(PaymentStatus.SETTLEMENT_PENDING);

        when(paymentRepository.findByPaymentReference("SP_PAY_TEST123"))
                .thenReturn(Optional.of(payment));

        // Another callback has already claimed settlement.
        when(paymentRepository.claimPaymentSettlement(
                eq("payment-123"),
                any(Instant.class),
                eq("MOCK_TXN_123")
        )).thenReturn(0L);


        assertThrows(
                BadRequestException.class,
                () -> paymentService.processMockPayment(
                        "SP_PAY_TEST123",
                        request,
                        "customer@example.com"
                )
        );

        verify(paymentRepository).claimPaymentSettlement(
                eq("payment-123"),
                any(Instant.class),
                eq("MOCK_TXN_123")
        );

        verifyNoInteractions(reservationRedisService);

        verify(orderRepository, never())
                .markOrderConfirmed(anyString(), anyString());

        verify(ticketService, never()).issueTickets(anyString());

        verify(paymentRepository, never())
                .completePaymentSettlement("payment-123");
    }
}
