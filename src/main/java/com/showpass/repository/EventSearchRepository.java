
package com.showpass.repository;

import com.showpass.model.Event;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

public interface EventSearchRepository {

    Page<Event> searchPublishedEvents(
            String keyword,
            String category,
            Instant startDate,
            Instant endDateExclusive,
            List<String> venueIds,
            Pageable pageable
    );
}
