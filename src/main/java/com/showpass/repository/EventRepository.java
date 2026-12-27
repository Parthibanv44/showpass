package com.showpass.repository;

import com.showpass.model.Event;
import com.showpass.model.enums.EventStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface EventRepository
        extends MongoRepository<Event, String>, EventSearchRepository {

    List<Event> findByOrganizerId(String organizerId);

    List<Event> findByStatus(EventStatus status);

    List<Event> findByCategoryIgnoreCase(String category);

    boolean existsByVenueIdAndStartDateTimeLessThanAndEndDateTimeGreaterThan(
            String venueId,
            Instant endDateTime,
            Instant startDateTime
    );

    boolean existsByVenueIdAndStatusAndStartDateTimeLessThanAndEndDateTimeGreaterThanAndIdNot(
            String venueId,
            EventStatus status,
            Instant requestedEndDateTime,
            Instant requestedStartDateTime,
            String excludedEventId
    );
}
