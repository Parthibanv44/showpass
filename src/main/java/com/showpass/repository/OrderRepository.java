
package com.showpass.repository;

import com.showpass.model.Order;
import com.showpass.model.enums.OrderStatus;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.util.List;
import java.util.Optional;

public interface OrderRepository
        extends MongoRepository<Order, String> {

    Optional<Order> findByReservationId(String reservationId);

    List<Order> findByUserId(String userId);

    List<Order> findByUserIdAndStatus(
            String userId,
            OrderStatus status
    );

    boolean existsByReservationId(String reservationId);


    @Query("{ '_id': ?0, 'status': 'PENDING' }")
    @Update("{ '$set': { 'status': 'CONFIRMED', 'paymentId': ?1 } }")
    long markOrderConfirmed(
            String orderId,
            String paymentId
    );

    @Query("{ '_id': ?0, 'status': 'PENDING' }")
    @Update("{ '$set': { 'status': 'CANCELLED' } }")
    long markOrderCancelled(String orderId);

    @Query("{ '_id': ?0, 'status': 'PENDING' }")
    @Update("{ '$set': { 'status': 'EXPIRED' } }")
    long markOrderExpired(String orderId);

}
