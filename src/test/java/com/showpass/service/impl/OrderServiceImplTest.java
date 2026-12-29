
package com.showpass.service.impl;

import com.showpass.dto.request.OrderRequest;
import com.showpass.dto.response.OrderResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.model.Order;
import com.showpass.model.Reservation;
import com.showpass.model.TicketType;
import com.showpass.model.User;
import com.showpass.model.enums.OrderStatus;
import com.showpass.model.enums.ReservationStatus;
import com.showpass.repository.OrderRepository;
import com.showpass.repository.ReservationRepository;
import com.showpass.repository.TicketTypeRepository;
import com.showpass.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private TicketTypeRepository ticketTypeRepository;

    @Mock
    private OrderCreationTransactionService orderCreationTransactionService;

    @Mock
    private UserRepository userRepository;

    private OrderServiceImpl orderService;

    private User customer;
    private Reservation reservation;
    private TicketType ticketType;

    @BeforeEach
    void setUp() {

        orderService = new OrderServiceImpl(
                orderRepository,
                reservationRepository,
                ticketTypeRepository,
                userRepository,
                orderCreationTransactionService
        );

        customer = new User();
        customer.setId("user-123");
        customer.setEmail("customer@example.com");
        customer.setActive(true);

        reservation = new Reservation();
        reservation.setId("reservation-123");
        reservation.setUserId("user-123");
        reservation.setEventId("event-123");
        reservation.setTicketTypeId("ticket-123");
        reservation.setQuantity(2);
        reservation.setStatus(ReservationStatus.ACTIVE);
        reservation.setExpiresAt(Instant.now().plusSeconds(600));

        ticketType = new TicketType();
        ticketType.setEventId("event-123");
        ticketType.setName("Regular");
        ticketType.setPrice(new BigDecimal("999.00"));
        ticketType.setActive(true);
    }

    private void mockValidOrderCreation() {

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        lenient().when(reservationRepository.claimActiveReservation(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class)
        )).thenReturn(1L);

        lenient().when(orderRepository.existsByReservationId("reservation-123"))
                .thenReturn(false);

        lenient().when(ticketTypeRepository.findById("ticket-123"))
                .thenReturn(Optional.of(ticketType));

        lenient().when(orderCreationTransactionService.createOrder(
                any(Order.class),
                nullable(String.class),
                eq("customer@example.com")
        )).thenAnswer(invocation -> {

            Order order = invocation.getArgument(0);

            order.setId("order-123");
            order.setTotalAmount(new BigDecimal("1998.00"));
            order.setDiscountAmount(BigDecimal.ZERO);

            return order;
        });
    }


    @Test
    void createOrder_shouldCreateOrderSuccessfully() {

        mockValidOrderCreation();

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");

        OrderResponse response = orderService.createOrder(
                request,
                "customer@example.com"
        );

        assertNotNull(response);
        assertEquals("order-123", response.getId());
        assertEquals("reservation-123", response.getReservationId());
        assertEquals(2, response.getQuantity());
        assertEquals(0, new BigDecimal("999.00")
                .compareTo(response.getUnitPrice()));
        assertEquals(0, new BigDecimal("1998.00")
                .compareTo(response.getTotalAmount()));
        assertEquals(OrderStatus.PENDING, response.getStatus());

        verify(orderCreationTransactionService).createOrder(
                any(Order.class),
                any(),
                eq("customer@example.com")
        );
    }

    @Test
    void createOrder_shouldRejectInactiveCustomer() {

        customer.setActive(false);

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");

        assertThrows(
                ForbiddenException.class,
                () -> orderService.createOrder(
                        request,
                        "customer@example.com"
                )
        );

        verifyNoInteractions(reservationRepository);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void createOrder_shouldRejectReservationOwnedByAnotherUser() {

        mockValidOrderCreation();
        reservation.setUserId("another-user");

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");

        lenient().when(reservationRepository.claimActiveReservation(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class)
        )).thenReturn(1L);

        assertThrows(
                ForbiddenException.class,
                () -> orderService.createOrder(
                        request,
                        "customer@example.com"
                )
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void createOrder_shouldRejectExpiredReservation() {

        mockValidOrderCreation();
        reservation.setExpiresAt(Instant.now().minusSeconds(60));

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");

        when(reservationRepository.claimActiveReservation(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class)
        )).thenReturn(0L);

        assertThrows(
                BadRequestException.class,
                () -> orderService.createOrder(
                        request,
                        "customer@example.com"
                )
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void createOrder_shouldRejectInactiveReservation() {

        mockValidOrderCreation();
        reservation.setStatus(ReservationStatus.CANCELLED);

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");

        when(reservationRepository.claimActiveReservation(
                eq("reservation-123"),
                eq("user-123"),
                any(Instant.class)
        )).thenReturn(0L);

        assertThrows(
                BadRequestException.class,
                () -> orderService.createOrder(
                        request,
                        "customer@example.com"
                )
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void createOrder_shouldRejectDuplicateOrder() {

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        lenient().when(orderRepository.existsByReservationId("reservation-123"))
                .thenReturn(true);

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");

        assertThrows(
                BadRequestException.class,
                () -> orderService.createOrder(
                        request,
                        "customer@example.com"
                )
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void createOrder_shouldRejectInactiveTicketType() {

        mockValidOrderCreation();
        ticketType.setActive(false);

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");

        assertThrows(
                BadRequestException.class,
                () -> orderService.createOrder(
                        request,
                        "customer@example.com"
                )
        );

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void getMyOrders_shouldReturnCustomerOrders() {

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        Order order = new Order();
        order.setId("order-123");
        order.setUserId("user-123");
        order.setReservationId("reservation-123");
        order.setQuantity(2);
        order.setUnitPrice(new BigDecimal("999.00"));
        order.setTotalAmount(new BigDecimal("1998.00"));
        order.setStatus(OrderStatus.PENDING);

        when(orderRepository.findByUserId("user-123"))
                .thenReturn(List.of(order));

        List<OrderResponse> responses =
                orderService.getMyOrders("customer@example.com");

        assertEquals(1, responses.size());
        assertEquals("order-123", responses.get(0).getId());
    }

    @Test
    void getOrderById_shouldReturnOrderForOwner() {

        Order order = new Order();
        order.setId("order-123");
        order.setUserId("user-123");
        order.setReservationId("reservation-123");
        order.setQuantity(2);
        order.setStatus(OrderStatus.PENDING);

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        OrderResponse response = orderService.getOrderById(
                "order-123",
                "customer@example.com"
        );

        assertEquals("order-123", response.getId());
        assertEquals("user-123", response.getUserId());
    }

    @Test
    void getOrderById_shouldRejectAnotherCustomer() {

        Order order = new Order();
        order.setId("order-123");
        order.setUserId("another-user");

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

        assertThrows(
                ForbiddenException.class,
                () -> orderService.getOrderById(
                        "order-123",
                        "customer@example.com"
                )
        );
    }

    @Test
    void getOrderById_shouldRejectUnknownOrder() {

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findById("unknown-order"))
                .thenReturn(Optional.empty());

        assertThrows(
                com.showpass.exception.ResourceNotFoundException.class,
                () -> orderService.getOrderById(
                        "unknown-order",
                        "customer@example.com"
                )
        );
    }


    @Test
    void createOrder_shouldPassPromoCodeToTransactionService() {

        mockValidOrderCreation();

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");
        request.setPromoCode("WELCOME20");

        OrderResponse response = orderService.createOrder(
                request,
                "customer@example.com"
        );

        assertNotNull(response);

        verify(orderCreationTransactionService).createOrder(
                any(Order.class),
                eq("WELCOME20"),
                eq("customer@example.com")
        );
    }


    @Test
    void createOrder_shouldResetReservationWhenTransactionFails() {

        mockValidOrderCreation();

        when(orderCreationTransactionService.createOrder(
                any(Order.class),
                any(),
                eq("customer@example.com")
        )).thenThrow(new RuntimeException("Transaction failed"));

        OrderRequest request = new OrderRequest();
        request.setReservationId("reservation-123");
        request.setPromoCode("WELCOME20");

        assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(
                        request,
                        "customer@example.com"
                )
        );

        verify(reservationRepository).resetProcessingReservation(
                "reservation-123",
                "user-123"
        );
    }

}
