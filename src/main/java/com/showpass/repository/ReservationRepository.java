
package com.showpass.repository;

import com.showpass.model.Reservation;
import com.showpass.model.enums.ReservationStatus;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.time.Instant;
import java.util.List;

public interface ReservationRepository
        extends MongoRepository<Reservation, String> {

    List<Reservation> findByUserId(String userId);

    List<Reservation> findByUserIdAndStatus(
            String userId,
            ReservationStatus status
    );

    List<Reservation> findByEventId(String eventId);

    @Query("{ '_id': ?0, 'status': 'ACTIVE' }")
    @Update("{ '$set': { 'status': 'EXPIRED' } }")
    long markExpired(String id);

    @Query("{ '_id': ?0, 'userId': ?1, 'status': 'ACTIVE' }")
    @Update("{ '$set': { 'status': 'CANCELLATION_PENDING' } }")
    long markCancellationPending(String id, String userId);

    @Query("{ '_id': ?0, 'status': 'CANCELLATION_PENDING' }")
    @Update("{ '$set': { 'status': 'CANCELLED' } }")
    long markCancellationCompleted(String id);

    @Query("{ '_id': ?0, 'status': 'ACTIVE', 'expiresAt': { '$lte': ?1 } }")
    @Update("{ '$set': { 'status': 'EXPIRY_PENDING' } }")
    long markExpiryPending(String id, Instant now);

    @Query("{ '_id': ?0, 'status': 'EXPIRY_PENDING' }")
    @Update("{ '$set': { 'status': 'EXPIRED' } }")
    long markExpiryCompleted(String id);

    List<Reservation> findByStatusAndExpiresAtLessThanEqual(
            ReservationStatus status,
            Instant expiresAt
    );

    List<Reservation> findByStatus(ReservationStatus status);

    @Query("{ '_id': ?0, 'userId': ?1, 'status': 'ACTIVE', 'expiresAt': { '$gt': ?2 } }")
    @Update("{ '$set': { 'status': 'PROCESSING' } }")
    long claimActiveReservation(
            String reservationId,
            String userId,
            Instant now
    );

    @Query("{ '_id': ?0, 'userId': ?1, 'status': 'PROCESSING' }")
    @Update("{ '$set': { 'status': 'ACTIVE' } }")
    long resetProcessingReservation(
            String reservationId,
            String userId
    );


    // PROCESSING -> PAYMENT_PENDING
    // Also updates the reservation expiry to the payment deadline.
    @Query("{ '_id': ?0, 'userId': ?1, 'status': 'PROCESSING', 'expiresAt': { '$gt': ?2 } }")
    @Update("{ '$set': { 'status': 'PAYMENT_PENDING', 'expiresAt': ?3 } }")
    long claimReservationForPayment(
            String reservationId,
            String userId,
            Instant now,
            Instant paymentExpiresAt
    );

    // PAYMENT_PENDING -> CONFIRMED
    @Query("{ '_id': ?0, 'status': 'PAYMENT_PENDING' }")
    @Update("{ '$set': { 'status': 'CONFIRMED' } }")
    long markPaymentReservationConfirmed(String reservationId);

    // PAYMENT_PENDING -> EXPIRY_PENDING after payment deadline.
    @Query("{ '_id': ?0, 'status': 'PAYMENT_PENDING', 'expiresAt': { '$lte': ?1 } }")
    @Update("{ '$set': { 'status': 'EXPIRY_PENDING' } }")
    long markPaymentExpiryPending(
            String reservationId,
            Instant now
    );

    // PAYMENT_PENDING -> EXPIRY_PENDING after a verified failure.
    @Query("{ '_id': ?0, 'status': 'PAYMENT_PENDING' }")
    @Update("{ '$set': { 'status': 'EXPIRY_PENDING' } }")
    long markPaymentReleasePending(String reservationId);


    @Query("{ '_id': ?0, 'userId': ?1, 'status': 'PAYMENT_PENDING' }")
    @Update("{ '$set': { 'status': 'PROCESSING', 'expiresAt': ?2 } }")
    long resetPaymentPendingReservation(
            String reservationId,
            String userId,
            Instant originalExpiry
    );

}
