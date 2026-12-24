
package com.showpass.service.impl;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.response.EventResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.User;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.EventService;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public EventServiceImpl(EventRepository eventRepository,
                            UserRepository userRepository) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    @Override
    public EventResponse createEvent(EventRequest request, String organizerEmail) {

        User organizer = userRepository.findByEmail(
                organizerEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("Organizer not found")
        );

        validateOrganizer(organizer);

        if (!request.getEndDateTime().isAfter(request.getStartDateTime())) {
            throw new BadRequestException(
                    "Event end date must be after start date"
            );
        }

        Event event = new Event();
        event.setTitle(request.getTitle().trim());
        event.setDescription(request.getDescription());
        event.setCategory(request.getCategory().trim());
        event.setVenueId(request.getVenueId().trim());
        event.setOrganizerId(organizer.getId());
        event.setStartDateTime(request.getStartDateTime());
        event.setEndDateTime(request.getEndDateTime());
        event.setStatus(EventStatus.DRAFT);

        Event savedEvent = eventRepository.save(event);

        return mapToResponse(savedEvent);
    }

    @Override
    public EventResponse getEventById(String eventId) {

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );

        return mapToResponse(event);
    }

    @Override
    public List<EventResponse> getPublishedEvents() {

        return eventRepository.findByStatus(EventStatus.PUBLISHED)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public List<EventResponse> getMyEvents(String organizerEmail) {

        User organizer = userRepository.findByEmail(
                organizerEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("Organizer not found")
        );

        validateOrganizer(organizer);

        return eventRepository.findByOrganizerId(organizer.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private void validateOrganizer(User organizer) {

        if (organizer.getRole() != UserRole.ORGANIZER) {
            throw new ForbiddenException(
                    "Only organizers can perform this operation"
            );
        }
    }

    private EventResponse mapToResponse(Event event) {

        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getCategory(),
                event.getOrganizerId(),
                event.getVenueId(),
                event.getStartDateTime(),
                event.getEndDateTime(),
                event.getStatus(),
                event.getCreatedAt()
        );
    }
}
