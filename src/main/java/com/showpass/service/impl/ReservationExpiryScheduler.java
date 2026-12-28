
package com.showpass.service.impl;

import com.showpass.model.Reservation;
import com.showpass.model.enums.ReservationStatus;
import com.showpass.repository.ReservationRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class ReservationExpiryScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(ReservationExpiryScheduler.class);

    private final ReservationRepository reservationRepository;
    private final ReservationRedisService reservationRedisService;

    public ReservationExpiryScheduler(
            ReservationRepository reservationRepository,
            ReservationRedisService reservationRedisService
    ) {
        this.reservationRepository = reservationRepository;
        this.reservationRedisService = reservationRedisService;
    }

    @Scheduled(fixedDelay = 5000)
    public void processReservationReleases() {

        claimExpiredReservations();

        processPending(
                ReservationStatus.CANCELLATION_PENDING,
                ReservationStatus.CANCELLED
        );

        processPending(
                ReservationStatus.EXPIRY_PENDING,
                ReservationStatus.EXPIRED
        );
    }

    private void claimExpiredReservations() {

        Instant now = Instant.now();

        List<Reservation> expiredReservations =
                reservationRepository
                        .findByStatusAndExpiresAtLessThanEqual(
                                ReservationStatus.ACTIVE,
                                now
                        );

        for (Reservation reservation : expiredReservations) {

            long claimed = reservationRepository.markExpiryPending(
                    reservation.getId(),
                    now
            );

            if (claimed == 1) {
                log.info(
                        "Claimed expired reservation {}",
                        reservation.getId()
                );
            }
        }
    }

    private void processPending(
            ReservationStatus pendingStatus,
            ReservationStatus terminalStatus
    ) {
        List<Reservation> pendingReservations =
                reservationRepository.findByStatus(pendingStatus);

        for (Reservation reservation : pendingReservations) {

            try {
                boolean released =
                        reservationRedisService.releaseReservation(
                                reservation.getId(),
                                terminalStatus
                        );

                if (!released) {
                    log.error(
                            "Could not release inventory for reservation {}. Status remains {}",
                            reservation.getId(),
                            pendingStatus
                    );
                    continue;
                }

                long completed;

                if (terminalStatus == ReservationStatus.CANCELLED) {
                    completed =
                            reservationRepository.markCancellationCompleted(
                                    reservation.getId()
                            );
                } else {
                    completed =
                            reservationRepository.markExpiryCompleted(
                                    reservation.getId()
                            );
                }

                if (completed == 1) {
                    log.info(
                            "Reservation {} completed with status {}",
                            reservation.getId(),
                            terminalStatus
                    );
                } else {
                    log.warn(
                            "Reservation {} inventory released; MongoDB finalization will be retried",
                            reservation.getId()
                    );
                }

            } catch (RuntimeException exception) {
                log.error(
                        "Failed processing reservation {}. It will be retried.",
                        reservation.getId(),
                        exception
                );
            }
        }
    }
}
