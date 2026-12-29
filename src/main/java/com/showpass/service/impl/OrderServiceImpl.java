
package com.showpass.service.impl;

import com.showpass.dto.request.OrderRequest;
import com.showpass.dto.response.OrderResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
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
import com.showpass.service.OrderService;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ReservationRepository reservationRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final UserRepository userRepository;
    private final OrderCreationTransactionService orderCreationTransactionService;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            ReservationRepository reservationRepository,
            TicketTypeRepository ticketTypeRepository,
            UserRepository userRepository, OrderCreationTransactionService orderCreationTransactionService
    ) {
        this.orderRepository = orderRepository;
        this.reservationRepository = reservationRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.userRepository = userRepository;
        this.orderCreationTransactionService = orderCreationTransactionService;
    }


    @Override
    public OrderResponse createOrder(
            OrderRequest request,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        if (!user.isActive()) {
            throw new ForbiddenException("User account is inactive");
        }

        Reservation reservation = reservationRepository
                .findById(request.getReservationId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Reservation not found")
                );

        if (!reservation.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to create an order for this reservation"
            );
        }

        long claimed = reservationRepository.claimActiveReservation(
                reservation.getId(),
                user.getId(),
                Instant.now()
        );

        if (claimed != 1) {
            throw new BadRequestException(
                    "Reservation is expired, inactive or already being processed"
            );
        }

        try {
            if (orderRepository.existsByReservationId(reservation.getId())) {
                throw new BadRequestException(
                        "An order already exists for this reservation"
                );
            }

            TicketType ticketType = ticketTypeRepository
                    .findById(reservation.getTicketTypeId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Ticket type not found")
                    );

            if (!ticketType.isActive()) {
                throw new BadRequestException("Ticket type is inactive");
            }

            BigDecimal unitPrice = ticketType.getPrice();

            BigDecimal subtotal = unitPrice.multiply(
                    BigDecimal.valueOf(reservation.getQuantity())
            ).setScale(2, java.math.RoundingMode.HALF_UP);

            Order order = new Order();
            order.setReservationId(reservation.getId());
            order.setUserId(user.getId());
            order.setEventId(reservation.getEventId());
            order.setTicketTypeId(reservation.getTicketTypeId());
            order.setQuantity(reservation.getQuantity());
            order.setUnitPrice(unitPrice);
            order.setSubtotalAmount(subtotal);
            order.setDiscountAmount(BigDecimal.ZERO);
            order.setTotalAmount(subtotal);
            order.setCurrency("INR");

            Order savedOrder = orderCreationTransactionService.createOrder(
                    order,
                    request.getPromoCode(),
                    userEmail
            );

            return toResponse(savedOrder);

        } catch (RuntimeException exception) {

            try {
                reservationRepository.resetProcessingReservation(
                        reservation.getId(),
                        user.getId()
                );
            } catch (RuntimeException rollbackException) {
                exception.addSuppressed(rollbackException);
            }

            throw exception;
        }
    }



    @Override
    public List<OrderResponse> getMyOrders(String userEmail) {

        User user = getUserByEmail(userEmail);

        return orderRepository.findByUserId(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public OrderResponse getOrderById(
            String orderId,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        if (!order.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to access this order"
            );
        }

        return toResponse(order);
    }

    private User getUserByEmail(String email) {

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));
    }

    private OrderResponse toResponse(Order order) {

        return new OrderResponse(
                order.getId(),
                order.getReservationId(),
                order.getUserId(),
                order.getEventId(),
                order.getTicketTypeId(),
                order.getQuantity(),
                order.getUnitPrice(),
                order.getSubtotalAmount(),
                order.getDiscountAmount(),
                order.getPromoCodeId(),
                order.getPromoCode(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getStatus(),
                order.getPaymentId(),
                order.getCreatedAt()
        );
    }
}
