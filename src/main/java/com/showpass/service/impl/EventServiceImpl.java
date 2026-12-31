
package com.showpass.service.impl;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.request.EventUpdateRequest;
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
import com.showpass.repository.VenueRepository;
import com.showpass.service.EventService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final VenueRepository venueRepository;

    public EventServiceImpl(EventRepository eventRepository,
                            UserRepository userRepository, VenueRepository venueRepository) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.venueRepository = venueRepository;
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
    public EventResponse getEventById(String eventId, String requesterEmail) {

        Event event = findEvent(eventId);

        // Published events are publicly visible.
        if (event.getStatus() == EventStatus.PUBLISHED) {
            return mapToResponse(event);
        }

        if (requesterEmail == null || requesterEmail.isBlank()) {
            throw new ResourceNotFoundException("Event not found");
        }

        // Draft and cancelled events are visible only to their owner.
        User requester = userRepository.findByEmail(
                requesterEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("Event not found")
        );

        if (!event.getOrganizerId().equals(requester.getId())
                || requester.getRole() != UserRole.ORGANIZER) {
            throw new ResourceNotFoundException("Event not found");
        }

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


    @Override
    public EventResponse updateEvent(
            String eventId,
            EventUpdateRequest request,
            String organizerEmail
    ) {
        User organizer = findOrganizer(organizerEmail);

        Event event = findEvent(eventId);

        validateOwnership(event, organizer);

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BadRequestException(
                    "Only draft events can be updated"
            );
        }

        validateEventDates(
                request.getStartDateTime(),
                request.getEndDateTime()
        );

        event.setTitle(request.getTitle().trim());
        event.setDescription(request.getDescription());
        event.setCategory(request.getCategory().trim());
        event.setStartDateTime(request.getStartDateTime());
        event.setEndDateTime(request.getEndDateTime());

        return mapToResponse(eventRepository.save(event));
    }

    @Override
    public EventResponse publishEvent(
            String eventId,
            String organizerEmail
    ) {
        User organizer = findOrganizer(organizerEmail);

        Event event = findEvent(eventId);

        validateOwnership(event, organizer);

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BadRequestException(
                    "Only draft events can be published"
            );
        }

        validateEventDates(
                event.getStartDateTime(),
                event.getEndDateTime()
        );

        boolean venueUnavailable =
                eventRepository
                        .existsByVenueIdAndStatusAndStartDateTimeLessThanAndEndDateTimeGreaterThanAndIdNot(
                                event.getVenueId(),
                                EventStatus.PUBLISHED,
                                event.getEndDateTime(),
                                event.getStartDateTime(),
                                event.getId()
                        );

        if (venueUnavailable) {
            throw new BadRequestException(
                    "Venue is already booked for the selected time"
            );
        }

        event.setStatus(EventStatus.PUBLISHED);

        return mapToResponse(eventRepository.save(event));
    }

    @Override
    public EventResponse cancelEvent(
            String eventId,
            String organizerEmail
    ) {
        User organizer = findOrganizer(organizerEmail);

        Event event = findEvent(eventId);

        validateOwnership(event, organizer);

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BadRequestException(
                    "Only published events can be cancelled"
            );
        }

        event.setStatus(EventStatus.CANCELLED);

        return mapToResponse(eventRepository.save(event));
    }

    @Override
    public Page<EventResponse> searchPublishedEvents(
            String keyword,
            String category,
            String city,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    ) {
        if (startDate != null && endDate != null
                && endDate.isBefore(startDate)) {
            throw new BadRequestException(
                    "End date must not be before start date"
            );
        }

        ZoneId zone = ZoneId.of("Asia/Kolkata");

        Instant start = startDate == null
                ? null
                : startDate.atStartOfDay(zone).toInstant();

        // Exclusive upper boundary includes the entire end date.
        Instant endExclusive = endDate == null
                ? null
                : endDate.plusDays(1).atStartOfDay(zone).toInstant();

        List<String> venueIds = null;

        if (city != null && !city.isBlank()) {
            venueIds = venueRepository
                    .findByCityIgnoreCaseAndActiveTrue(city.trim())
                    .stream()
                    .map(venue -> venue.getId())
                    .toList();
        }

        return eventRepository.searchPublishedEvents(
                keyword,
                category,
                start,
                endExclusive,
                venueIds,
                pageable
        ).map(this::mapToResponse);
    }


    private User findOrganizer(String organizerEmail) {
        User organizer = userRepository.findByEmail(
                organizerEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("Organizer not found")
        );

        validateOrganizer(organizer);

        return organizer;
    }

    private Event findEvent(String eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );
    }

    private void validateOwnership(Event event, User organizer) {
        if (!event.getOrganizerId().equals(organizer.getId())) {
            throw new ForbiddenException(
                    "You are not authorized to manage this event"
            );
        }
    }

    private void validateEventDates(
            java.time.Instant startDateTime,
            java.time.Instant endDateTime
    ) {
        if (!endDateTime.isAfter(startDateTime)) {
            throw new BadRequestException(
                    "Event end date must be after start date"
            );
        }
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
