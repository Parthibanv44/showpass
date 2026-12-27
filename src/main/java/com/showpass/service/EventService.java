
package com.showpass.service;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.request.EventUpdateRequest;
import com.showpass.dto.response.EventResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDate;

import java.util.List;

public interface EventService {

    EventResponse createEvent(EventRequest request, String organizerEmail);

    EventResponse getEventById(String eventId, String requesterEmail);

    List<EventResponse> getPublishedEvents();

    List<EventResponse> getMyEvents(String organizerEmail);

    EventResponse updateEvent(
            String eventId,
            EventUpdateRequest request,
            String organizerEmail
    );

    EventResponse publishEvent(String eventId, String organizerEmail);

    EventResponse cancelEvent(String eventId, String organizerEmail);

    Page<EventResponse> searchPublishedEvents(
            String keyword,
            String category,
            String city,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    );
}
