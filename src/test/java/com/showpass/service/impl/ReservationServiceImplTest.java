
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceImplTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private TicketTypeRepository ticketTypeRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReservationRedisService reservationRedisService;

    @InjectMocks
    private ReservationServiceImpl reservationService;

    private User user;
    private TicketType ticketType;
    private Event event;
    private ReservationRequest request;

    @BeforeEach
    void setUp() {

        user = mock(User.class);
        lenient().when(user.getId()).thenReturn("user-123");
        lenient().when(user.isActive()).thenReturn(true);

        ticketType = mock(TicketType.class);
        lenient().when(ticketType.getId()).thenReturn("ticket-123");
        lenient().when(ticketType.getEventId()).thenReturn("event-123");
        lenient().when(ticketType.isActive()).thenReturn(true);
        lenient().when(ticketType.getAvailableQuantity()).thenReturn(100);
        lenient().when(ticketType.getMaxPerOrder()).thenReturn(5);

        event = mock(Event.class);
        lenient().when(event.getId()).thenReturn("event-123");
        lenient().when(event.getStatus()).thenReturn(EventStatus.PUBLISHED);

        request = new ReservationRequest();
        request.setTicketTypeId("ticket-123");
        request.setQuantity(2);

        lenient().when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(user));

        lenient().when(ticketTypeRepository.findById("ticket-123"))
                .thenReturn(Optional.of(ticketType));

        lenient().when(eventRepository.findById("event-123"))
                .thenReturn(Optional.of(event));
    }

    @Test
    void createReservation_shouldSaveReservationSuccessfully() {

        when(reservationRedisService.reserveTickets(
                any(), any(), anyInt()
        )).thenReturn(true);

        when(reservationRepository.save(any(Reservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservationResponse response =
                reservationService.createReservation(
                        request,
                        "customer@example.com"
                );

        assertNotNull(response);
        assertEquals("user-123", response.getUserId());
        assertEquals("event-123", response.getEventId());
        assertEquals("ticket-123", response.getTicketTypeId());
        assertEquals(2, response.getQuantity());
        assertEquals(ReservationStatus.ACTIVE, response.getStatus());
        assertNotNull(response.getExpiresAt());

        verify(reservationRedisService).initializeInventory(
                "ticket-123", 100
        );

        verify(reservationRedisService).reserveTickets(
                eq("ticket-123"),
                anyString(),
                eq(2)
        );

        verify(reservationRepository).save(any(Reservation.class));
    }

    @Test
    void createReservation_shouldRejectWhenRedisInventoryUnavailable() {

        when(reservationRedisService.reserveTickets(
                any(), any(), anyInt()
        )).thenReturn(false);

        assertThrows(
                BadRequestException.class,
                () -> reservationService.createReservation(
                        request,
                        "customer@example.com"
                )
        );

        verify(reservationRepository, never())
                .save(any(Reservation.class));
    }

    @Test
    void createReservation_shouldReleaseRedisWhenMongoSaveFails() {

        when(reservationRedisService.reserveTickets(
                any(), any(), anyInt()
        )).thenReturn(true);

        when(reservationRepository.save(any(Reservation.class)))
                .thenThrow(new RuntimeException("MongoDB unavailable"));

        assertThrows(
                RuntimeException.class,
                () -> reservationService.createReservation(
                        request,
                        "customer@example.com"
                )
        );

        verify(reservationRedisService).releaseReservation(anyString());
    }


    @Test
    void createReservation_shouldRejectUnknownUser() {

        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> reservationService.createReservation(
                        request, "unknown@example.com"
                )
        );

        verifyNoInteractions(reservationRedisService);
    }

    @Test
    void createReservation_shouldRejectInactiveUser() {

        when(user.isActive()).thenReturn(false);

        assertThrows(
                ForbiddenException.class,
                () -> reservationService.createReservation(
                        request, "customer@example.com"
                )
        );

        verifyNoInteractions(reservationRedisService);
    }

    @Test
    void createReservation_shouldRejectInactiveTicketType() {

        when(ticketType.isActive()).thenReturn(false);

        assertThrows(
                BadRequestException.class,
                () -> reservationService.createReservation(
                        request, "customer@example.com"
                )
        );

        verifyNoInteractions(reservationRedisService);
    }

    @Test
    void createReservation_shouldRejectQuantityAboveMaxPerOrder() {

        request.setQuantity(6);

        assertThrows(
                BadRequestException.class,
                () -> reservationService.createReservation(
                        request, "customer@example.com"
                )
        );

        verifyNoInteractions(reservationRedisService);
    }

    @Test
    void createReservation_shouldRejectUnpublishedEvent() {

        when(event.getStatus()).thenReturn(EventStatus.DRAFT);

        assertThrows(
                BadRequestException.class,
                () -> reservationService.createReservation(
                        request, "customer@example.com"
                )
        );

        verifyNoInteractions(reservationRedisService);
    }


    @Test
    void getMyReservations_shouldReturnCurrentUserReservations() {

        Reservation reservation = new Reservation();
        reservation.setUserId("user-123");
        reservation.setEventId("event-123");
        reservation.setTicketTypeId("ticket-123");
        reservation.setQuantity(2);
        reservation.setStatus(ReservationStatus.ACTIVE);

        when(reservationRepository.findByUserId("user-123"))
                .thenReturn(List.of(reservation));

        List<ReservationResponse> responses =
                reservationService.getMyReservations("customer@example.com");

        assertEquals(1, responses.size());
        assertEquals("user-123", responses.get(0).getUserId());
        assertEquals(ReservationStatus.ACTIVE, responses.get(0).getStatus());
    }

    @Test
    void getReservationById_shouldRejectAnotherUsersReservation() {

        Reservation reservation = new Reservation();
        reservation.setUserId("another-user");

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        assertThrows(
                ForbiddenException.class,
                () -> reservationService.getReservationById(
                        "reservation-123",
                        "customer@example.com"
                )
        );
    }

    @Test
    void cancelReservation_shouldCancelActiveReservation() {

        Reservation reservation = new Reservation();
        reservation.setUserId("user-123");
        reservation.setStatus(ReservationStatus.ACTIVE);

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.markCancellationPending(
                "reservation-123", "user-123"
        )).thenReturn(1L);

        when(reservationRedisService.releaseReservation(
                "reservation-123",
                ReservationStatus.CANCELLED
        )).thenReturn(true);

        when(reservationRepository.markCancellationCompleted(
                "reservation-123"
        )).thenReturn(1L);

        reservationService.cancelReservation(
                "reservation-123",
                "customer@example.com"
        );

        verify(reservationRepository).markCancellationPending(
                "reservation-123", "user-123"
        );

        verify(reservationRedisService).releaseReservation(
                "reservation-123",
                ReservationStatus.CANCELLED
        );

        verify(reservationRepository).markCancellationCompleted(
                "reservation-123"
        );
    }

    @Test
    void cancelReservation_shouldRejectExpiredReservation() {

        Reservation reservation = new Reservation();
        reservation.setUserId("user-123");
        reservation.setStatus(ReservationStatus.EXPIRED);

        when(reservationRepository.findById("reservation-123"))
                .thenReturn(Optional.of(reservation));

        assertThrows(
                BadRequestException.class,
                () -> reservationService.cancelReservation(
                        "reservation-123",
                        "customer@example.com"
                )
        );

        verify(reservationRedisService, never())
                .releaseReservation(anyString());

        verify(reservationRepository, never())
                .save(any(Reservation.class));
    }


}
