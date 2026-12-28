
package com.showpass.service.impl;

import com.showpass.dto.request.TicketTypeRequest;
import com.showpass.dto.response.TicketTypeResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.TicketType;
import com.showpass.model.User;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.TicketTypeRepository;
import com.showpass.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketTypeServiceImplTest {

    @Mock
    private TicketTypeRepository ticketTypeRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TicketTypeServiceImpl ticketTypeService;

    private User organizer;
    private Event event;
    private TicketTypeRequest request;

    @BeforeEach
    void setUp() {
        organizer = new User();
        organizer.setId("organizer-101");
        organizer.setEmail("organizer@example.com");
        organizer.setRole(UserRole.ORGANIZER);
        organizer.setActive(true);

        event = new Event();
        event.setId("event-101");
        event.setOrganizerId("organizer-101");
        event.setStatus(EventStatus.DRAFT);

        request = new TicketTypeRequest();
        request.setName("Regular");
        request.setDescription("Regular admission");
        request.setPrice(new BigDecimal("999.00"));
        request.setTotalQuantity(500);
        request.setMaxPerOrder(5);
    }

    @Test
    void createTicketType_shouldCreateSuccessfully() {
        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));
        when(ticketTypeRepository.existsByEventIdAndNameIgnoreCase(
                "event-101", "Regular"))
                .thenReturn(false);
        when(ticketTypeRepository.save(any(TicketType.class)))
                .thenAnswer(invocation -> {
                    TicketType ticket = invocation.getArgument(0);
                    ticket.setId("ticket-101");
                    return ticket;
                });

        TicketTypeResponse response = ticketTypeService.createTicketType(
                "event-101", request, "organizer@example.com");

        assertEquals("ticket-101", response.getId());
        assertEquals("Regular", response.getName());
        assertEquals(new BigDecimal("999.00"), response.getPrice());
        assertEquals(500, response.getTotalQuantity());
        assertEquals(500, response.getAvailableQuantity());
        assertEquals(0, response.getSoldQuantity());

        verify(ticketTypeRepository).save(any(TicketType.class));
    }

    @Test
    void createTicketType_shouldRejectCustomer() {
        organizer.setRole(UserRole.CUSTOMER);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        assertThrows(ForbiddenException.class, () ->
                ticketTypeService.createTicketType(
                        "event-101", request, "organizer@example.com"));

        verifyNoInteractions(eventRepository);
        verify(ticketTypeRepository, never()).save(any());
    }

    @Test
    void createTicketType_shouldRejectAnotherOrganizersEvent() {
        event.setOrganizerId("another-organizer");

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(ForbiddenException.class, () ->
                ticketTypeService.createTicketType(
                        "event-101", request, "organizer@example.com"));

        verify(ticketTypeRepository, never()).save(any());
    }

    @Test
    void createTicketType_shouldRejectPublishedEvent() {
        event.setStatus(EventStatus.PUBLISHED);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                ticketTypeService.createTicketType(
                        "event-101", request, "organizer@example.com"));

        verify(ticketTypeRepository, never()).save(any());
    }

    @Test
    void createTicketType_shouldRejectDuplicateName() {
        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));
        when(ticketTypeRepository.existsByEventIdAndNameIgnoreCase(
                "event-101", "Regular"))
                .thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                ticketTypeService.createTicketType(
                        "event-101", request, "organizer@example.com"));

        verify(ticketTypeRepository, never()).save(any());
    }

    @Test
    void createTicketType_shouldRejectMaxPerOrderAboveInventory() {
        request.setMaxPerOrder(600);

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(BadRequestException.class, () ->
                ticketTypeService.createTicketType(
                        "event-101", request, "organizer@example.com"));

        verify(ticketTypeRepository, never()).save(any());
    }

    @Test
    void createTicketType_shouldRejectUnknownEvent() {
        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));
        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                ticketTypeService.createTicketType(
                        "event-101", request, "organizer@example.com"));

        verify(ticketTypeRepository, never()).save(any());
    }
}
