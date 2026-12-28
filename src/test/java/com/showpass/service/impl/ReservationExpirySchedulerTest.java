
package com.showpass.service.impl;

import com.showpass.model.Reservation;
import com.showpass.model.enums.ReservationStatus;
import com.showpass.repository.ReservationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationExpirySchedulerTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ReservationRedisService reservationRedisService;

    private ReservationExpiryScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new ReservationExpiryScheduler(
                reservationRepository,
                reservationRedisService
        );
    }

    @Test
    void shouldRecoverPendingCancellation() {

        Reservation reservation = new Reservation();
        reservation.setId("reservation-123");
        reservation.setStatus(
                ReservationStatus.CANCELLATION_PENDING
        );

        when(reservationRepository
                .findByStatusAndExpiresAtLessThanEqual(
                        eq(ReservationStatus.ACTIVE),
                        any(Instant.class)
                )).thenReturn(List.of());

        when(reservationRepository.findByStatus(
                ReservationStatus.CANCELLATION_PENDING
        )).thenReturn(List.of(reservation));

        when(reservationRedisService.releaseReservation(
                "reservation-123",
                ReservationStatus.CANCELLED
        )).thenReturn(true);

        when(reservationRepository.markCancellationCompleted(
                "reservation-123"
        )).thenReturn(1L);

        when(reservationRepository.findByStatus(
                ReservationStatus.EXPIRY_PENDING
        )).thenReturn(List.of());

        scheduler.processReservationReleases();

        verify(reservationRedisService).releaseReservation(
                "reservation-123",
                ReservationStatus.CANCELLED
        );

        verify(reservationRepository).markCancellationCompleted(
                "reservation-123"
        );
    }

    @Test
    void shouldClaimAndProcessExpiredReservation() {

        Reservation reservation = new Reservation();
        reservation.setId("reservation-456");
        reservation.setStatus(ReservationStatus.ACTIVE);

        when(reservationRepository
                .findByStatusAndExpiresAtLessThanEqual(
                        eq(ReservationStatus.ACTIVE),
                        any(Instant.class)
                )).thenReturn(List.of(reservation));

        when(reservationRepository.markExpiryPending(
                eq("reservation-456"),
                any(Instant.class)
        )).thenReturn(1L);

        when(reservationRepository.findByStatus(
                ReservationStatus.CANCELLATION_PENDING
        )).thenReturn(List.of());

        when(reservationRepository.findByStatus(
                ReservationStatus.EXPIRY_PENDING
        )).thenReturn(List.of(reservation));

        when(reservationRedisService.releaseReservation(
                "reservation-456",
                ReservationStatus.EXPIRED
        )).thenReturn(true);

        when(reservationRepository.markExpiryCompleted(
                "reservation-456"
        )).thenReturn(1L);

        scheduler.processReservationReleases();

        verify(reservationRepository).markExpiryPending(
                eq("reservation-456"),
                any(Instant.class)
        );

        verify(reservationRedisService).releaseReservation(
                "reservation-456",
                ReservationStatus.EXPIRED
        );

        verify(reservationRepository).markExpiryCompleted(
                "reservation-456"
        );
    }

    @Test
    void shouldKeepCancellationPendingWhenRedisReleaseFails() {

        Reservation reservation = new Reservation();
        reservation.setId("reservation-789");
        reservation.setStatus(
                ReservationStatus.CANCELLATION_PENDING
        );

        when(reservationRepository
                .findByStatusAndExpiresAtLessThanEqual(
                        eq(ReservationStatus.ACTIVE),
                        any(Instant.class)
                )).thenReturn(List.of());

        when(reservationRepository.findByStatus(
                ReservationStatus.CANCELLATION_PENDING
        )).thenReturn(List.of(reservation));

        when(reservationRedisService.releaseReservation(
                "reservation-789",
                ReservationStatus.CANCELLED
        )).thenReturn(false);

        when(reservationRepository.findByStatus(
                ReservationStatus.EXPIRY_PENDING
        )).thenReturn(List.of());

        scheduler.processReservationReleases();

        verify(reservationRedisService).releaseReservation(
                "reservation-789",
                ReservationStatus.CANCELLED
        );

        verify(reservationRepository, never())
                .markCancellationCompleted("reservation-789");
    }
}
