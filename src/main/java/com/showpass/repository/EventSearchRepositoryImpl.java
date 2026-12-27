
package com.showpass.repository;

import com.showpass.model.Event;
import com.showpass.model.enums.EventStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Repository
public class EventSearchRepositoryImpl implements EventSearchRepository {

    private final MongoTemplate mongoTemplate;

    public EventSearchRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<Event> searchPublishedEvents(
            String keyword,
            String category,
            Instant startDate,
            Instant endDateExclusive,
            List<String> venueIds,
            Pageable pageable
    ) {
        List<Criteria> criteriaList = new ArrayList<>();

        // Customers can discover only published events.
        criteriaList.add(
                Criteria.where("status").is(EventStatus.PUBLISHED)
        );

        // Search event title.
        if (keyword != null && !keyword.isBlank()) {
            String escapedKeyword = Pattern.quote(keyword.trim());

            criteriaList.add(
                    Criteria.where("title")
                            .regex(escapedKeyword, "i")
            );
        }

        // Filter by category.
        if (category != null && !category.isBlank()) {
            criteriaList.add(
                    Criteria.where("category")
                            .regex("^" + Pattern.quote(category.trim()) + "$", "i")
            );
        }

        // Events overlapping the requested date range.
        if (startDate != null) {
            criteriaList.add(
                    Criteria.where("endDateTime").gt(startDate)
            );
        }

        if (endDateExclusive != null) {
            criteriaList.add(
                    Criteria.where("startDateTime").lt(endDateExclusive)
            );
        }

        // Filter by active venue IDs when city is provided.
        if (venueIds != null) {
            if (venueIds.isEmpty()) {
                return Page.empty(pageable);
            }

            criteriaList.add(
                    Criteria.where("venueId").in(venueIds)
            );
        }

        Query query = new Query(
                new Criteria().andOperator(
                        criteriaList.toArray(new Criteria[0])
                )
        );

        long total = mongoTemplate.count(query, Event.class);

        query.with(pageable);

        List<Event> events = mongoTemplate.find(query, Event.class);

        return new PageImpl<>(events, pageable, total);
    }
}
