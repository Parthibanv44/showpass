
package com.showpass.service;

import com.showpass.dto.request.ReservationRequest;
import com.showpass.dto.response.ReservationResponse;

import java.util.List;

public interface ReservationService {

    ReservationResponse createReservation(
            ReservationRequest request,
            String userEmail
    );

    List<ReservationResponse> getMyReservations(
            String userEmail
    );

    ReservationResponse getReservationById(
            String reservationId,
            String userEmail
    );

    void cancelReservation(
            String reservationId,
            String userEmail
    );
}
