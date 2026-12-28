
package com.showpass.controller;

import com.showpass.dto.request.ReservationRequest;
import com.showpass.dto.response.ReservationResponse;
import com.showpass.service.ReservationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(
            ReservationService reservationService
    ) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> createReservation(
            @Valid @RequestBody ReservationRequest request,
            Authentication authentication
    ) {
        ReservationResponse response =
                reservationService.createReservation(
                        request,
                        authentication.getName()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/my")
    public ResponseEntity<List<ReservationResponse>> getMyReservations(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                reservationService.getMyReservations(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/{reservationId}")
    public ResponseEntity<ReservationResponse> getReservationById(
            @PathVariable String reservationId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                reservationService.getReservationById(
                        reservationId,
                        authentication.getName()
                )
        );
    }

    @DeleteMapping("/{reservationId}")
    public ResponseEntity<Void> cancelReservation(
            @PathVariable String reservationId,
            Authentication authentication
    ) {
        reservationService.cancelReservation(
                reservationId,
                authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }
}
