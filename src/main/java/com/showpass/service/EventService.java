
package com.showpass.service;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.response.EventResponse;

import java.util.List;

public interface EventService {

    EventResponse createEvent(EventRequest request, String organizerEmail);

    EventResponse getEventById(String eventId);

    List<EventResponse> getPublishedEvents();

    List<EventResponse> getMyEvents(String organizerEmail);
}
