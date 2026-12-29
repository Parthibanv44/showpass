
package com.showpass.repository;

import com.showpass.model.Payment;
import com.showpass.model.enums.PaymentStatus;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends MongoRepository<Payment, String> {

    Optional<Payment> findByPaymentReference(String paymentReference);

    List<Payment> findByOrderId(String orderId);

    List<Payment> findByUserId(String userId);

    Optional<Payment> findByOrderIdAndStatus(
            String orderId,
            PaymentStatus status
    );

    boolean existsByPaymentReference(String paymentReference);

    List<Payment> findByStatusAndExpiresAtLessThanEqual(
            PaymentStatus status,
            Instant expiresAt
    );

    @Query("{ '_id': ?0, 'status': 'CREATED' }")
    @Update("{ '$set': { 'status': 'FAILED', 'processedAt': ?1, 'failureReason': ?2 } }")
    long markPaymentFailed(
            String paymentId,
            Instant processedAt,
            String failureReason
    );

    // Claim an expired payment for cleanup.
    @Query("{ '_id': ?0, 'status': 'CREATED', 'expiresAt': { '$lte': ?1 } }")
    @Update("{ '$set': { 'status': 'EXPIRY_PENDING', 'processedAt': ?1 } }")
    long claimPaymentExpiry(
            String paymentId,
            Instant now
    );

    // Complete expiry after order and reservation cleanup.
    @Query("{ '_id': ?0, 'status': 'EXPIRY_PENDING' }")
    @Update("{ '$set': { 'status': 'EXPIRED' } }")
    long completePaymentExpiry(String paymentId);


    // Claim successful payment for settlement.
    @Query("{ '_id': ?0, 'status': 'CREATED' }")
    @Update("{ '$set': { 'status': 'SETTLEMENT_PENDING', 'processedAt': ?1, 'gatewayTransactionId': ?2 } }")
    long claimPaymentSettlement(
            String paymentId,
            Instant processedAt,
            String gatewayTransactionId
    );

    // Complete settlement after order and reservation confirmation.
    @Query("{ '_id': ?0, 'status': 'SETTLEMENT_PENDING' }")
    @Update("{ '$set': { 'status': 'SUCCESS' } }")
    long completePaymentSettlement(String paymentId);


    // Claim a failed payment for recovery processing.
    @Query("{ '_id': ?0, 'status': 'CREATED' }")
    @Update("{ '$set': { 'status': 'FAILURE_PENDING', 'processedAt': ?1, 'failureReason': ?2 } }")
    long claimPaymentFailure(
            String paymentId,
            Instant processedAt,
            String failureReason
    );

    // Complete failure only after inventory and order cleanup.
    @Query("{ '_id': ?0, 'status': 'FAILURE_PENDING' }")
    @Update("{ '$set': { 'status': 'FAILED' } }")
    long completePaymentFailure(String paymentId);

    List<Payment> findByStatus(PaymentStatus status);
}
