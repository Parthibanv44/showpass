package com.showpass.service.impl;

import com.showpass.dto.response.TicketResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.Ticket;
import com.showpass.model.Order;
import com.showpass.model.User;
import com.showpass.model.enums.OrderStatus;
import com.showpass.model.enums.TicketStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.TicketRepository;
import com.showpass.repository.OrderRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.QrCodeService;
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
    private final QrCodeService qrCodeService;
    private final EventRepository eventRepository;

    public TicketServiceImpl(
            TicketRepository ticketRepository,
            OrderRepository orderRepository,
            UserRepository userRepository, QrCodeService qrCodeService, EventRepository eventRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.qrCodeService = qrCodeService;
        this.eventRepository = eventRepository;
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
                Ticket savedTicket = ticketRepository.save(ticket);
                existingTickets.add(savedTicket);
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

    @Override
    public byte[] getMyTicketQrCode(
            String ticketId,
            String userEmail
    ) {
        TicketResponse ticket = getTicketById(ticketId, userEmail);

        return qrCodeService.generateQrCode(
                ticket.qrToken(),
                300,
                300
        );
    }

    @Override
    public TicketResponse checkInTicket(
            String qrToken,
            String organizerEmail
    ) {
        // 1. Find ticket using QR token
        Ticket ticket = ticketRepository.findByQrToken(qrToken)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Invalid ticket QR code")
                );

        // 2. Find authenticated user
        User user = userRepository.findByEmail(
                organizerEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("User not found")
        );

        // 3. Verify user role
        boolean isAdmin = user.getRole() == UserRole.ADMIN;
        boolean isOrganizer = user.getRole() == UserRole.ORGANIZER;

        if (!isAdmin && !isOrganizer) {
            throw new ForbiddenException(
                    "Only organizers and admins can check in tickets"
            );
        }

        // 4. Verify event exists
        Event event = eventRepository.findById(ticket.getEventId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );

        // 5. Verify organizer owns the event
        if (isOrganizer && !event.getOrganizerId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not authorized to check in tickets for this event"
            );
        }

        // 6. Verify ticket is eligible for check-in
        if (ticket.getStatus() != TicketStatus.ISSUED) {
            throw new BadRequestException(
                    "Ticket has already been checked in or is no longer valid"
            );
        }

        // 7. Atomically update ticket status
        Instant checkedInAt = Instant.now();

        long updated = ticketRepository.checkInTicket(
                ticket.getId(),
                ticket.getEventId(),
                checkedInAt
        );

        if (updated != 1) {
            throw new BadRequestException(
                    "Ticket has already been checked in or is no longer valid"
            );
        }

        // 8. Retrieve updated ticket
        Ticket checkedInTicket = ticketRepository.findById(ticket.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Ticket not found")
                );

        return mapToResponse(checkedInTicket);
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