
package com.showpass.service.impl;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.request.EventUpdateRequest;
import com.showpass.dto.response.EventResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.InvalidCredentialsException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.User;
import com.showpass.model.Venue;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.UserRepository;

import com.showpass.repository.VenueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventServiceImplTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EventServiceImpl eventService;

    @Mock
    private VenueRepository venueRepository;

    private User organizer;
    private EventRequest eventRequest;

    @BeforeEach
    void setUp() {
        organizer = new User();
        organizer.setId("organizer-101");
        organizer.setEmail("organizer@example.com");
        organizer.setRole(UserRole.ORGANIZER);
        organizer.setActive(true);

        eventRequest = new EventRequest();
        eventRequest.setTitle("Java Developer Conference");
        eventRequest.setDescription("A technology conference");
        eventRequest.setCategory("Technology");
        eventRequest.setVenueId("venue-101");
        eventRequest.setStartDateTime(
                Instant.parse("2027-06-15T09:00:00Z"));
        eventRequest.setEndDateTime(
                Instant.parse("2027-06-15T18:00:00Z"));
    }

    @Test
    void createEvent_shouldCreateEventSuccessfully() {

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.save(any(Event.class)))
                .thenAnswer(invocation -> {
                    Event event = invocation.getArgument(0);
                    event.setId("event-101");
                    return event;
                });

        EventResponse response = eventService.createEvent(
                eventRequest, "organizer@example.com");

        assertNotNull(response);
        assertEquals("event-101", response.getId());
        assertEquals("Java Developer Conference", response.getTitle());
        assertEquals("organizer-101", response.getOrganizerId());
        assertEquals(EventStatus.DRAFT, response.getStatus());

        verify(eventRepository, times(1)).save(any(Event.class));
    }


    @Test
    void createEvent_shouldRejectCustomer() {

        organizer.setRole(UserRole.CUSTOMER);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        assertThrows(ForbiddenException.class,
                () -> eventService.createEvent(
                        eventRequest, "organizer@example.com"));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void createEvent_shouldRejectInvalidDateRange() {

        eventRequest.setEndDateTime(
                Instant.parse("2027-06-15T08:00:00Z"));

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        assertThrows(BadRequestException.class,
                () -> eventService.createEvent(
                        eventRequest, "organizer@example.com"));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void createEvent_shouldRejectUnknownOrganizer() {
        EventRequest request = new EventRequest();

        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                eventService.createEvent(request, "unknown@example.com")
        );

        verify(eventRepository, never()).save(any(Event.class));
    }


    @Test
    void getEventById_shouldReturnEventSuccessfully() {

        Event event = new Event();
        event.setId("event-101");
        event.setTitle("Java Developer Conference");
        event.setDescription("A technology conference");
        event.setCategory("Technology");
        event.setOrganizerId("organizer-101");
        event.setVenueId("venue-101");
        event.setStartDateTime(
                Instant.parse("2027-06-15T09:00:00Z"));
        event.setEndDateTime(
                Instant.parse("2027-06-15T18:00:00Z"));
        event.setStatus(EventStatus.PUBLISHED);

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        EventResponse response = eventService.getEventById("event-101", "organizer@example.com");

        assertNotNull(response);
        assertEquals("event-101", response.getId());
        assertEquals("Java Developer Conference", response.getTitle());
        assertEquals("organizer-101", response.getOrganizerId());
        assertEquals(EventStatus.PUBLISHED, response.getStatus());

        verify(eventRepository, times(1)).findById("event-101");
    }


    @Test
    void getEventById_shouldThrowExceptionWhenEventNotFound() {

        when(eventRepository.findById("invalid-event"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> eventService.getEventById(
                        "invalid-event",
                        "organizer@example.com"
                ));

        verify(eventRepository, times(1))
                .findById("invalid-event");
    }


    @Test
    void getPublishedEvents_shouldReturnPublishedEvents() {

        Event event = new Event();
        event.setId("event-101");
        event.setTitle("Java Developer Conference");
        event.setCategory("Technology");
        event.setOrganizerId("organizer-101");
        event.setVenueId("venue-101");
        event.setStatus(EventStatus.PUBLISHED);

        when(eventRepository.findByStatus(EventStatus.PUBLISHED))
                .thenReturn(List.of(event));

        List<EventResponse> responses = eventService.getPublishedEvents();

        assertNotNull(responses);
        assertEquals(1, responses.size());
        assertEquals("event-101", responses.get(0).getId());
        assertEquals(EventStatus.PUBLISHED, responses.get(0).getStatus());

        verify(eventRepository, times(1))
                .findByStatus(EventStatus.PUBLISHED);
    }


    @Test
    void getMyEvents_shouldReturnOrganizerEvents() {

        Event event = new Event();
        event.setId("event-101");
        event.setTitle("Java Developer Conference");
        event.setCategory("Technology");
        event.setOrganizerId("organizer-101");
        event.setVenueId("venue-101");
        event.setStatus(EventStatus.DRAFT);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findByOrganizerId("organizer-101"))
                .thenReturn(List.of(event));

        List<EventResponse> responses =
                eventService.getMyEvents("organizer@example.com");

        assertNotNull(responses);
        assertEquals(1, responses.size());
        assertEquals("event-101", responses.get(0).getId());
        assertEquals("organizer-101", responses.get(0).getOrganizerId());

        verify(userRepository, times(1))
                .findByEmail("organizer@example.com");

        verify(eventRepository, times(1))
                .findByOrganizerId("organizer-101");
    }

    private Event createTestEvent(EventStatus status) {
        Event event = new Event();

        event.setId("event-101");
        event.setTitle("Java Developer Conference");
        event.setDescription("A technology conference");
        event.setCategory("Technology");
        event.setOrganizerId("organizer-101");
        event.setVenueId("venue-101");
        event.setStartDateTime(
                Instant.parse("2027-06-15T09:00:00Z")
        );
        event.setEndDateTime(
                Instant.parse("2027-06-15T18:00:00Z")
        );
        event.setStatus(status);

        return event;
    }

    private EventUpdateRequest createUpdateRequest() {
        EventUpdateRequest request = new EventUpdateRequest();

        request.setTitle("Updated Java Conference");
        request.setDescription("Updated conference description");
        request.setCategory("Technology");
        request.setStartDateTime(
                Instant.parse("2027-07-15T09:00:00Z")
        );
        request.setEndDateTime(
                Instant.parse("2027-07-15T18:00:00Z")
        );

        return request;
    }

    @Test
    void updateEvent_shouldRejectAnotherOrganizersEvent() {

        Event event = createTestEvent(EventStatus.DRAFT);
        event.setOrganizerId("another-organizer");

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(ForbiddenException.class, () ->
                eventService.updateEvent(
                        "event-101",
                        createUpdateRequest(),
                        "organizer@example.com"
                )
        );

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void updateEvent_shouldRejectPublishedEvent() {

        Event event = createTestEvent(EventStatus.PUBLISHED);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                eventService.updateEvent(
                        "event-101",
                        createUpdateRequest(),
                        "organizer@example.com"
                )
        );

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void updateEvent_shouldRejectInvalidDateRange() {

        Event event = createTestEvent(EventStatus.DRAFT);

        EventUpdateRequest request = createUpdateRequest();
        request.setEndDateTime(
                Instant.parse("2027-07-15T08:00:00Z")
        );

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                eventService.updateEvent(
                        "event-101",
                        request,
                        "organizer@example.com"
                )
        );

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void cancelEvent_shouldRejectDraftEvent() {

        Event event = createTestEvent(EventStatus.DRAFT);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                eventService.cancelEvent(
                        "event-101",
                        "organizer@example.com"
                )
        );

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void updateEvent_shouldUpdateDraftEventSuccessfully() {
        Event event = createTestEvent(EventStatus.DRAFT);

        EventUpdateRequest request = new EventUpdateRequest();
        request.setTitle("Updated Java Conference");
        request.setDescription("Updated description");
        request.setCategory("Technology");
        request.setStartDateTime(Instant.parse("2027-07-15T09:00:00Z"));
        request.setEndDateTime(Instant.parse("2027-07-15T18:00:00Z"));

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.updateEvent(
                "event-101", request, "organizer@example.com");

        assertEquals("Updated Java Conference", response.getTitle());
        assertEquals(EventStatus.DRAFT, response.getStatus());
    }

    @Test
    void publishEvent_shouldPublishDraftEventSuccessfully() {
        Event event = createTestEvent(EventStatus.DRAFT);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.publishEvent(
                "event-101", "organizer@example.com");

        assertEquals(EventStatus.PUBLISHED, response.getStatus());
    }

    @Test
    void publishEvent_shouldRejectAlreadyPublishedEvent() {
        Event event = createTestEvent(EventStatus.PUBLISHED);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                eventService.publishEvent("event-101", "organizer@example.com"));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void cancelEvent_shouldCancelPublishedEventSuccessfully() {
        Event event = createTestEvent(EventStatus.PUBLISHED);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.cancelEvent(
                "event-101", "organizer@example.com");

        assertEquals(EventStatus.CANCELLED, response.getStatus());
    }

    @Test
    void cancelEvent_shouldRejectAlreadyCancelledEvent() {
        Event event = createTestEvent(EventStatus.CANCELLED);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                eventService.cancelEvent("event-101", "organizer@example.com"));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void cancelEvent_shouldRejectDifferentOrganizer() {
        Event event = createTestEvent(EventStatus.PUBLISHED);

        User anotherOrganizer = new User();
        anotherOrganizer.setId("organizer-202");
        anotherOrganizer.setEmail("another@example.com");
        anotherOrganizer.setRole(UserRole.ORGANIZER);
        anotherOrganizer.setActive(true);

        when(userRepository.findByEmail("another@example.com"))
                .thenReturn(Optional.of(anotherOrganizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(ForbiddenException.class, () ->
                eventService.cancelEvent("event-101", "another@example.com"));

        verify(eventRepository, never()).save(any(Event.class));
    }


    @Test
    void publishEvent_shouldRejectCancelledEvent() {
        Event event = createTestEvent(EventStatus.CANCELLED);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                eventService.publishEvent(
                        "event-101",
                        "organizer@example.com"
                ));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void updateEvent_shouldRejectCancelledEvent() {
        Event event = createTestEvent(EventStatus.CANCELLED);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                eventService.updateEvent(
                        "event-101",
                        createUpdateRequest(),
                        "organizer@example.com"
                ));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void updateEvent_shouldRejectCustomer() {
        organizer.setRole(UserRole.CUSTOMER);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        assertThrows(ForbiddenException.class, () ->
                eventService.updateEvent(
                        "event-101",
                        createUpdateRequest(),
                        "organizer@example.com"
                ));

        verify(eventRepository, never()).save(any(Event.class));
        verify(eventRepository, never()).findById(anyString());
    }

    @Test
    void publishEvent_shouldRejectCustomer() {
        organizer.setRole(UserRole.CUSTOMER);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        assertThrows(ForbiddenException.class, () ->
                eventService.publishEvent(
                        "event-101",
                        "organizer@example.com"
                ));

        verify(eventRepository, never()).save(any(Event.class));
        verify(eventRepository, never()).findById(anyString());
    }

    @Test
    void cancelEvent_shouldRejectCustomer() {
        organizer.setRole(UserRole.CUSTOMER);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        assertThrows(ForbiddenException.class, () ->
                eventService.cancelEvent(
                        "event-101",
                        "organizer@example.com"
                ));

        verify(eventRepository, never()).save(any(Event.class));
        verify(eventRepository, never()).findById(anyString());
    }

    @Test
    void publishEvent_shouldRejectOverlappingVenueBooking() {
        Event event = createTestEvent(EventStatus.DRAFT);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        when(eventRepository
                .existsByVenueIdAndStatusAndStartDateTimeLessThanAndEndDateTimeGreaterThanAndIdNot(
                        "venue-101",
                        EventStatus.PUBLISHED,
                        event.getEndDateTime(),
                        event.getStartDateTime(),
                        "event-101"
                ))
                .thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                eventService.publishEvent(
                        "event-101",
                        "organizer@example.com"
                ));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void publishEvent_shouldSucceedWhenVenueIsAvailable() {
        Event event = createTestEvent(EventStatus.DRAFT);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        when(eventRepository
                .existsByVenueIdAndStatusAndStartDateTimeLessThanAndEndDateTimeGreaterThanAndIdNot(
                        "venue-101",
                        EventStatus.PUBLISHED,
                        event.getEndDateTime(),
                        event.getStartDateTime(),
                        "event-101"
                ))
                .thenReturn(false);

        when(eventRepository.save(any(Event.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EventResponse response = eventService.publishEvent(
                "event-101",
                "organizer@example.com"
        );

        assertEquals(EventStatus.PUBLISHED, response.getStatus());

        verify(eventRepository).save(any(Event.class));
    }

    @Test
    void searchPublishedEvents_shouldSearchByKeyword() {
        Pageable pageable = PageRequest.of(0, 10);
        Event event = createTestEvent(EventStatus.PUBLISHED);

        when(eventRepository.searchPublishedEvents(
                eq("Java"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(pageable)
        )).thenReturn(new PageImpl<>(List.of(event), pageable, 1));

        Page<EventResponse> result = eventService.searchPublishedEvents(
                "Java", null, null, null, null, pageable
        );

        assertEquals(1, result.getTotalElements());
        assertEquals("Java Developer Conference",
                result.getContent().get(0).getTitle());
    }

    @Test
    void searchPublishedEvents_shouldFilterByCategory() {
        Pageable pageable = PageRequest.of(0, 10);
        Event event = createTestEvent(EventStatus.PUBLISHED);

        when(eventRepository.searchPublishedEvents(
                isNull(),
                eq("Technology"),
                isNull(),
                isNull(),
                isNull(),
                eq(pageable)
        )).thenReturn(new PageImpl<>(List.of(event), pageable, 1));

        Page<EventResponse> result = eventService.searchPublishedEvents(
                null, "Technology", null, null, null, pageable
        );

        assertEquals(1, result.getTotalElements());
        assertEquals("Technology", result.getContent().get(0).getCategory());
    }

    @Test
    void searchPublishedEvents_shouldFilterByCity() {
        Pageable pageable = PageRequest.of(0, 10);

        Venue venue = new Venue();
        venue.setId("venue-101");
        venue.setCity("Coimbatore");

        Event event = createTestEvent(EventStatus.PUBLISHED);

        when(venueRepository.findByCityIgnoreCaseAndActiveTrue("Coimbatore"))
                .thenReturn(List.of(venue));

        when(eventRepository.searchPublishedEvents(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(List.of("venue-101")),
                eq(pageable)
        )).thenReturn(new PageImpl<>(List.of(event), pageable, 1));

        Page<EventResponse> result = eventService.searchPublishedEvents(
                null, null, "Coimbatore", null, null, pageable
        );

        assertEquals(1, result.getTotalElements());

        verify(venueRepository)
                .findByCityIgnoreCaseAndActiveTrue("Coimbatore");
    }

    @Test
    void searchPublishedEvents_shouldFilterByDateRange() {
        Pageable pageable = PageRequest.of(0, 10);
        Event event = createTestEvent(EventStatus.PUBLISHED);

        Instant expectedStart = LocalDate.of(2027, 6, 1)
                .atStartOfDay(ZoneId.of("Asia/Kolkata"))
                .toInstant();

        Instant expectedEndExclusive = LocalDate.of(2027, 7, 1)
                .atStartOfDay(ZoneId.of("Asia/Kolkata"))
                .toInstant();

        when(eventRepository.searchPublishedEvents(
                isNull(),
                isNull(),
                eq(expectedStart),
                eq(expectedEndExclusive),
                isNull(),
                eq(pageable)
        )).thenReturn(new PageImpl<>(List.of(event), pageable, 1));

        Page<EventResponse> result = eventService.searchPublishedEvents(
                null,
                null,
                null,
                LocalDate.of(2027, 6, 1),
                LocalDate.of(2027, 6, 30),
                pageable
        );

        assertEquals(1, result.getTotalElements());
    }

    @Test
    void searchPublishedEvents_shouldRejectInvalidDateRange() {
        Pageable pageable = PageRequest.of(0, 10);

        assertThrows(BadRequestException.class, () ->
                eventService.searchPublishedEvents(
                        null,
                        null,
                        null,
                        LocalDate.of(2027, 6, 30),
                        LocalDate.of(2027, 6, 1),
                        pageable
                )
        );

        verifyNoInteractions(eventRepository);
        verifyNoInteractions(venueRepository);
    }
}
