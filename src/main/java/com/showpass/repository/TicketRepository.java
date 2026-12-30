package com.showpass.repository;

import com.showpass.model.Ticket;
import com.showpass.model.enums.TicketStatus;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TicketRepository
        extends MongoRepository<Ticket, String> {

    List<Ticket> findByOrderId(String orderId);

    List<Ticket> findByUserId(String userId);

    List<Ticket> findByUserIdAndEventId(
            String userId,
            String eventId
    );

    Optional<Ticket> findByTicketNumber(String ticketNumber);

    Optional<Ticket> findByQrToken(String qrToken);

    boolean existsByOrderId(String orderId);

    boolean existsByQrToken(String qrToken);

    List<Ticket> findByEventIdAndStatus(
            String eventId,
            TicketStatus status
    );

    long countByOrderId(String orderId);

    Optional<Ticket> findByOrderIdAndTicketSequence(
            String orderId,
            Integer ticketSequence
    );

    long countByEventIdAndStatus(
            String eventId,
            TicketStatus status
    );

    @Query(value = "{ '_id': ?0, 'eventId': ?1, 'status': 'ISSUED' }")
    @Update("{ '$set': { 'status': 'CHECKED_IN', 'checkedInAt': ?2 } }")
    long checkInTicket(
            String ticketId,
            String eventId,
            Instant checkedInAt
    );
}