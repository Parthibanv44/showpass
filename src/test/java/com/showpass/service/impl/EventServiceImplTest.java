
package com.showpass.service.impl;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.response.EventResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.InvalidCredentialsException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.User;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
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

        EventResponse response = eventService.getEventById("event-101");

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
                () -> eventService.getEventById("invalid-event"));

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

}
