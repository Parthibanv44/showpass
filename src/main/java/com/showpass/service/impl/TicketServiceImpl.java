package com.showpass.service.impl;

import com.showpass.dto.response.TicketResponse;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Ticket;
import com.showpass.model.Order;
import com.showpass.model.User;
import com.showpass.model.enums.OrderStatus;
import com.showpass.model.enums.TicketStatus;
import com.showpass.repository.TicketRepository;
import com.showpass.repository.OrderRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.TicketService;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public TicketServiceImpl(
            TicketRepository ticketRepository,
            OrderRepository orderRepository,
            UserRepository userRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
    }

    private String generateQrToken() {
        byte[] token = new byte[32];
        SECURE_RANDOM.nextBytes(token);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(token);
    }

    private String generateTicketNumber() {
        return "SP-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase();
    }


    @Override
    public List<TicketResponse> issueTickets(String orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new IllegalStateException(
                    "Tickets can only be issued for confirmed orders"
            );
        }

        List<Ticket> existingTickets =
                ticketRepository.findByOrderId(orderId);

        for (int sequence = 1;
             sequence <= order.getQuantity();
             sequence++) {

            final int currentSequence = sequence;

            boolean alreadyExists = existingTickets.stream()
                    .anyMatch(ticket ->
                            ticket.getTicketSequence() != null
                                    && ticket.getTicketSequence() == currentSequence
                    );

            if (alreadyExists) {
                continue;
            }

            Ticket ticket = new Ticket();

            ticket.setTicketNumber(generateTicketNumber());
            ticket.setQrToken(generateQrToken());
            ticket.setOrderId(order.getId());
            ticket.setUserId(order.getUserId());
            ticket.setEventId(order.getEventId());
            ticket.setTicketTypeId(order.getTicketTypeId());
            ticket.setTicketSequence(sequence);
            ticket.setStatus(TicketStatus.ISSUED);
            ticket.setCreatedAt(Instant.now());

            try {
                ticketRepository.save(ticket);
            } catch (DuplicateKeyException exception) {

                boolean sequenceExists =
                        ticketRepository
                                .findByOrderIdAndTicketSequence(
                                        orderId, sequence
                                )
                                .isPresent();

                if (!sequenceExists) {
                    throw exception;
                }
            }
        }

        List<Ticket> issuedTickets =
                ticketRepository.findByOrderId(orderId);

        if (issuedTickets.size() != order.getQuantity()) {
            throw new IllegalStateException(
                    "Ticket issuance is incomplete. Please retry."
            );
        }

        return issuedTickets.stream()
                .sorted(Comparator.comparing(Ticket::getTicketSequence))
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public List<TicketResponse> getMyTickets(String userEmail) {

        User user = userRepository.findByEmail(
                userEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("User not found"));

        return ticketRepository.findByUserId(user.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public TicketResponse getTicketById(
            String ticketId,
            String userEmail
    ) {
        User user = userRepository.findByEmail(
                userEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("User not found"));

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Ticket not found"));

        if (!ticket.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not authorized to access this ticket"
            );
        }

        return mapToResponse(ticket);
    }

    private TicketResponse mapToResponse(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getTicketNumber(),
                ticket.getQrToken(),
                ticket.getOrderId(),
                ticket.getUserId(),
                ticket.getEventId(),
                ticket.getTicketTypeId(),
                ticket.getStatus(),
                ticket.getCreatedAt(),
                ticket.getCheckedInAt()
        );
    }
}