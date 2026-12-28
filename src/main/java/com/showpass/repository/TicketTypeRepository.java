
package com.showpass.repository;

import com.showpass.model.TicketType;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TicketTypeRepository
        extends MongoRepository<TicketType, String> {

    List<TicketType> findByEventId(String eventId);

    List<TicketType> findByEventIdAndActiveTrue(String eventId);

    boolean existsByEventIdAndNameIgnoreCase(
            String eventId,
            String name
    );
}
