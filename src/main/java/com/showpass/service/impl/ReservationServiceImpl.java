
package com.showpass.service.impl;

import com.showpass.dto.request.ReservationRequest;
import com.showpass.dto.response.ReservationResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.Reservation;
import com.showpass.model.TicketType;
import com.showpass.model.User;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.ReservationStatus;
import com.showpass.repository.EventRepository;
import com.showpass.repository.ReservationRepository;
import com.showpass.repository.TicketTypeRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.ReservationService;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final ReservationRedisService reservationRedisService;

    public ReservationServiceImpl(
            ReservationRepository reservationRepository,
            TicketTypeRepository ticketTypeRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            ReservationRedisService reservationRedisService
    ) {
        this.reservationRepository = reservationRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.reservationRedisService = reservationRedisService;
    }

    @Override
    public ReservationResponse createReservation(
            ReservationRequest request,
            String userEmail
    ) {
        String normalizedEmail =
                userEmail.trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        if (!user.isActive()) {
            throw new ForbiddenException("User account is inactive");
        }

        TicketType ticketType = ticketTypeRepository
                .findById(request.getTicketTypeId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Ticket type not found"));

        if (!ticketType.isActive()) {
            throw new BadRequestException("Ticket type is inactive");
        }

        if (request.getQuantity() <= 0) {
            throw new BadRequestException(
                    "Reservation quantity must be positive");
        }

        if (request.getQuantity() > ticketType.getMaxPerOrder()) {
            throw new BadRequestException(
                    "Quantity exceeds the maximum allowed per order");
        }

        Event event = eventRepository.findById(ticketType.getEventId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found"));

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BadRequestException(
                    "Tickets can only be reserved for published events");
        }

        String reservationId = UUID.randomUUID().toString();

        // Initialize Redis inventory only if it does not already exist.
        reservationRedisService.initializeInventory(
                ticketType.getId(),
                ticketType.getAvailableQuantity()
        );

        // Atomically reserve tickets in Redis.
        boolean reserved = reservationRedisService.reserveTickets(
                ticketType.getId(),
                reservationId,
                request.getQuantity()
        );

        if (!reserved) {
            throw new BadRequestException(
                    "Tickets are unavailable or inventory could not be reserved");
        }

        try {
            Instant now = Instant.now();

            Reservation reservation = new Reservation();

            reservation.setId(reservationId);
            reservation.setCreatedAt(now);
            reservation.setUserId(user.getId());
            reservation.setEventId(event.getId());
            reservation.setTicketTypeId(ticketType.getId());
            reservation.setQuantity(request.getQuantity());
            reservation.setStatus(ReservationStatus.ACTIVE);
            reservation.setExpiresAt(
                    now.plusSeconds(
                            ReservationRedisService.HOLD_DURATION_SECONDS
                    )
            );

            Reservation saved = reservationRepository.save(reservation);

            return toResponse(saved);

        } catch (RuntimeException exception) {
            // Roll back the Redis hold if MongoDB persistence fails.
            boolean released =
                    reservationRedisService.releaseReservation(reservationId);

            if (!released) {
                exception.addSuppressed(
                        new IllegalStateException(
                                "Could not release Redis inventory after persistence failure"
                        )
                );
            }

            throw exception;
        }
    }

    @Override
    public List<ReservationResponse> getMyReservations(String userEmail) {

        User user = getUserByEmail(userEmail);

        return reservationRepository.findByUserId(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public ReservationResponse getReservationById(
            String reservationId,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        Reservation reservation = reservationRepository
                .findById(reservationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Reservation not found"));

        if (!reservation.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to access this reservation");
        }

        return toResponse(reservation);
    }

    @Override
    public void cancelReservation(
            String reservationId,
            String userEmail
    ) {
        User user = getUserByEmail(userEmail);

        Reservation reservation = reservationRepository
                .findById(reservationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Reservation not found"));

        if (!reservation.getUserId().equals(user.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to cancel this reservation");
        }

        long claimed = reservationRepository.markCancellationPending(
                reservationId,
                user.getId()
        );

        if (claimed != 1) {
            throw new BadRequestException(
                    "Reservation is no longer active or is already being processed"
            );
        }

        boolean released = reservationRedisService.releaseReservation(
                reservationId,
                ReservationStatus.CANCELLED
        );

        if (!released) {
            throw new BadRequestException(
                    "Cancellation is pending inventory reconciliation"
            );
        }

        long completed =
                reservationRepository.markCancellationCompleted(reservationId);

        if (completed != 1) {
            throw new IllegalStateException(
                    "Inventory was released, but cancellation finalization is pending"
            );
        }
    }

    private User getUserByEmail(String email) {

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));
    }

    private ReservationResponse toResponse(Reservation reservation) {

        return new ReservationResponse(
                reservation.getId(),
                reservation.getUserId(),
                reservation.getEventId(),
                reservation.getTicketTypeId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getExpiresAt(),
                reservation.getCreatedAt()
        );
    }
}
