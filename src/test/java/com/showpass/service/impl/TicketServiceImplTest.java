package com.showpass.service.impl;

import com.showpass.dto.response.TicketResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.Order;
import com.showpass.model.Ticket;
import com.showpass.model.User;
import com.showpass.model.enums.OrderStatus;
import com.showpass.model.enums.TicketStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.OrderRepository;
import com.showpass.repository.TicketRepository;
import com.showpass.repository.UserRepository;

import com.showpass.service.QrCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceImplTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TicketServiceImpl ticketService;

    @Mock
    private QrCodeService qrCodeService;

    @Mock
    private EventRepository eventRepository;

    private Order confirmedOrder;
    private User customer;

    @BeforeEach
    void setUp() {
        confirmedOrder = new Order();
        confirmedOrder.setId("order-101");
        confirmedOrder.setUserId("user-101");
        confirmedOrder.setEventId("event-101");
        confirmedOrder.setTicketTypeId("type-101");
        confirmedOrder.setQuantity(2);
        confirmedOrder.setStatus(OrderStatus.CONFIRMED);

        customer = new User();
        customer.setId("user-101");
        customer.setEmail("customer@example.com");
    }

    @Test
    void issueTickets_shouldCreateOneTicketPerQuantity() {

        when(orderRepository.findById("order-101"))
                .thenReturn(Optional.of(confirmedOrder));



        when(ticketRepository.save(any(Ticket.class)))
                .thenAnswer(invocation -> {
                    Ticket ticket = invocation.getArgument(0);
                    ticket.setId("ticket-" + ticket.getTicketSequence());
                    return ticket;
                });

        Ticket firstTicket = createTicket(1);
        Ticket secondTicket = createTicket(2);
        when(ticketRepository.findByOrderId("order-101"))
                .thenReturn(
                        new ArrayList<>(),
                        List.of(firstTicket, secondTicket)
                );

        List<TicketResponse> result =
                ticketService.issueTickets("order-101");

        assertEquals(2, result.size());

        verify(ticketRepository, times(2)).save(any(Ticket.class));

        assertEquals("order-101", result.get(0).orderId());
        assertEquals(TicketStatus.ISSUED, result.get(0).status());
    }

    @Test
    void issueTickets_shouldNotCreateDuplicateTickets() {

        Ticket firstTicket = createTicket(1);
        Ticket secondTicket = createTicket(2);

        when(orderRepository.findById("order-101"))
                .thenReturn(Optional.of(confirmedOrder));

        when(ticketRepository.findByOrderId("order-101"))
                .thenReturn(List.of(firstTicket, secondTicket));

        List<TicketResponse> result =
                ticketService.issueTickets("order-101");

        assertEquals(2, result.size());

        verify(ticketRepository, never()).save(any(Ticket.class));
    }

    @Test
    void issueTickets_shouldRejectUnconfirmedOrder() {

        confirmedOrder.setStatus(OrderStatus.PENDING);

        when(orderRepository.findById("order-101"))
                .thenReturn(Optional.of(confirmedOrder));

        assertThrows(
                IllegalStateException.class,
                () -> ticketService.issueTickets("order-101")
        );

        verify(ticketRepository, never())
                .save(any(Ticket.class));
    }

    @Test
    void issueTickets_shouldThrowExceptionWhenOrderNotFound() {

        when(orderRepository.findById("invalid-order"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> ticketService.issueTickets("invalid-order")
        );

        verify(ticketRepository, never())
                .save(any(Ticket.class));
    }

    @Test
    void getMyTickets_shouldReturnCustomerTickets() {

        Ticket firstTicket = createTicket(1);
        Ticket secondTicket = createTicket(2);

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        when(ticketRepository.findByUserId("user-101"))
                .thenReturn(List.of(firstTicket, secondTicket));

        List<TicketResponse> result =
                ticketService.getMyTickets("customer@example.com");

        assertEquals(2, result.size());

        assertEquals("ticket-1", result.get(0).id());
        assertEquals("ticket-2", result.get(1).id());

        verify(ticketRepository).findByUserId("user-101");
    }

    @Test
    void getTicketById_shouldRejectAccessToAnotherUsersTicket() {

        User anotherCustomer = new User();
        anotherCustomer.setId("user-202");
        anotherCustomer.setEmail("another@example.com");

        Ticket ticket = createTicket(1);
        ticket.setUserId("user-101");

        when(userRepository.findByEmail("another@example.com"))
                .thenReturn(Optional.of(anotherCustomer));

        when(ticketRepository.findById("ticket-1"))
                .thenReturn(Optional.of(ticket));

        assertThrows(
                ForbiddenException.class,
                () -> ticketService.getTicketById(
                        "ticket-1",
                        "another@example.com"
                )
        );
    }

    @Test
    void getTicketById_shouldReturnTicketForOwner() {

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));

        Ticket ticket = createTicket(1);

        when(ticketRepository.findById("ticket-1"))
                .thenReturn(Optional.of(ticket));

        TicketResponse result = ticketService.getTicketById(
                "ticket-1",
                "customer@example.com"
        );

        assertNotNull(result);
        assertEquals("ticket-1", result.id());
        assertEquals("user-101", result.userId());
        assertEquals(TicketStatus.ISSUED, result.status());
    }

    @Test
    void checkInTicket_shouldSuccessfullyCheckInTicket() {

        // Arrange: Create organizer
        User organizer = new User();
        organizer.setId("organizer-101");
        organizer.setEmail("organizer@example.com");
        organizer.setRole(UserRole.ORGANIZER);

        // Arrange: Create event owned by organizer
        Event event = new Event();
        event.setId("event-101");
        event.setOrganizerId("organizer-101");

        // Arrange: Create ticket
        Ticket ticket = createTicket(1);

        Ticket checkedInTicket = createTicket(1);
        checkedInTicket.setStatus(TicketStatus.CHECKED_IN);
        checkedInTicket.setCheckedInAt(Instant.now());

        when(ticketRepository.findByQrToken("QR-TEST1"))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        when(ticketRepository.checkInTicket(
                eq("ticket-1"),
                eq("event-101"),
                any(Instant.class)
        )).thenReturn(1L);

        when(ticketRepository.findById("ticket-1"))
                .thenReturn(Optional.of(checkedInTicket));

        // Act
        TicketResponse result = ticketService.checkInTicket(
                "QR-TEST1",
                "organizer@example.com"
        );

        // Assert
        assertNotNull(result);
        assertEquals("ticket-1", result.id());
        assertEquals(TicketStatus.CHECKED_IN, result.status());
        assertNotNull(result.checkedInAt());

        verify(ticketRepository).checkInTicket(
                eq("ticket-1"),
                eq("event-101"),
                any(Instant.class)
        );
    }

    @Test
    void checkInTicket_shouldRejectInvalidQrToken() {

        when(ticketRepository.findByQrToken("INVALID-QR"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> ticketService.checkInTicket(
                        "INVALID-QR",
                        "organizer@example.com"
                )
        );

        verify(userRepository, never()).findByEmail(anyString());

        verify(ticketRepository, never()).checkInTicket(
                anyString(),
                anyString(),
                any(Instant.class)
        );
    }

    @Test
    void checkInTicket_shouldRejectOrganizerWhoDoesNotOwnEvent() {

        User anotherOrganizer = new User();
        anotherOrganizer.setId("organizer-202");
        anotherOrganizer.setEmail("another@example.com");
        anotherOrganizer.setRole(UserRole.ORGANIZER);

        Event event = new Event();
        event.setId("event-101");
        event.setOrganizerId("organizer-101");

        Ticket ticket = createTicket(1);

        when(ticketRepository.findByQrToken("QR-TEST1"))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByEmail("another@example.com"))
                .thenReturn(Optional.of(anotherOrganizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(
                ForbiddenException.class,
                () -> ticketService.checkInTicket(
                        "QR-TEST1",
                        "another@example.com"
                )
        );

        verify(ticketRepository, never()).checkInTicket(
                anyString(),
                anyString(),
                any(Instant.class)
        );
    }

    @Test
    void checkInTicket_shouldRejectCustomer() {

        User customerUser = new User();
        customerUser.setId("user-101");
        customerUser.setEmail("customer@example.com");
        customerUser.setRole(UserRole.CUSTOMER);

        Ticket ticket = createTicket(1);

        when(ticketRepository.findByQrToken("QR-TEST1"))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customerUser));

        assertThrows(
                ForbiddenException.class,
                () -> ticketService.checkInTicket(
                        "QR-TEST1",
                        "customer@example.com"
                )
        );

        verify(eventRepository, never()).findById(anyString());

        verify(ticketRepository, never()).checkInTicket(
                anyString(),
                anyString(),
                any(Instant.class)
        );
    }

    @Test
    void checkInTicket_shouldRejectAlreadyCheckedInTicket() {

        User organizer = new User();
        organizer.setId("organizer-101");
        organizer.setEmail("organizer@example.com");
        organizer.setRole(UserRole.ORGANIZER);

        Event event = new Event();
        event.setId("event-101");
        event.setOrganizerId("organizer-101");

        Ticket ticket = createTicket(1);
        ticket.setStatus(TicketStatus.CHECKED_IN);
        ticket.setCheckedInAt(Instant.now());

        when(ticketRepository.findByQrToken("QR-TEST1"))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        assertThrows(
                BadRequestException.class,
                () -> ticketService.checkInTicket(
                        "QR-TEST1",
                        "organizer@example.com"
                )
        );

        verify(ticketRepository, never()).checkInTicket(
                anyString(),
                anyString(),
                any(Instant.class)
        );
    }

    @Test
    void checkInTicket_shouldRejectConcurrentDuplicateScan() {

        User organizer = new User();
        organizer.setId("organizer-101");
        organizer.setEmail("organizer@example.com");
        organizer.setRole(UserRole.ORGANIZER);

        Event event = new Event();
        event.setId("event-101");
        event.setOrganizerId("organizer-101");

        Ticket ticket = createTicket(1);

        when(ticketRepository.findByQrToken("QR-TEST1"))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByEmail("organizer@example.com"))
                .thenReturn(Optional.of(organizer));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        // Another scan has already updated the ticket.
        when(ticketRepository.checkInTicket(
                eq("ticket-1"),
                eq("event-101"),
                any(Instant.class)
        )).thenReturn(0L);

        assertThrows(
                BadRequestException.class,
                () -> ticketService.checkInTicket(
                        "QR-TEST1",
                        "organizer@example.com"
                )
        );

        verify(ticketRepository).checkInTicket(
                eq("ticket-1"),
                eq("event-101"),
                any(Instant.class)
        );

        verify(ticketRepository, never()).findById("ticket-1");
    }

    @Test
    void checkInTicket_shouldAllowAdminForAnyEvent() {

        User admin = new User();
        admin.setId("admin-101");
        admin.setEmail("admin@example.com");
        admin.setRole(UserRole.ADMIN);

        Event event = new Event();
        event.setId("event-101");
        event.setOrganizerId("organizer-202");

        Ticket ticket = createTicket(1);

        Ticket checkedInTicket = createTicket(1);
        checkedInTicket.setStatus(TicketStatus.CHECKED_IN);
        checkedInTicket.setCheckedInAt(Instant.now());

        when(ticketRepository.findByQrToken("QR-TEST1"))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(admin));

        when(eventRepository.findById("event-101"))
                .thenReturn(Optional.of(event));

        when(ticketRepository.checkInTicket(
                eq("ticket-1"),
                eq("event-101"),
                any(Instant.class)
        )).thenReturn(1L);

        when(ticketRepository.findById("ticket-1"))
                .thenReturn(Optional.of(checkedInTicket));

        TicketResponse result = ticketService.checkInTicket(
                "QR-TEST1",
                "admin@example.com"
        );

        assertNotNull(result);
        assertEquals(TicketStatus.CHECKED_IN, result.status());

        verify(ticketRepository).checkInTicket(
                eq("ticket-1"),
                eq("event-101"),
                any(Instant.class)
        );
    }

    @Test
    void issueTickets_shouldCreateOnlyMissingTicketsOnRetry() {
        // Arrange
        confirmedOrder.setQuantity(3);
        Order order = confirmedOrder;

        Ticket existingTicket1 = createTicket(1);
        Ticket existingTicket2 = createTicket(2);

        when(orderRepository.findById(order.getId()))
                .thenReturn(Optional.of(order));

        when(ticketRepository.findByOrderId(order.getId()))
                .thenReturn(
                        new ArrayList<>(List.of(existingTicket1, existingTicket2)),
                        List.of(existingTicket1, existingTicket2, createTicket(3))
                );

        when(ticketRepository.save(any(Ticket.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        List<TicketResponse> result =
                ticketService.issueTickets(order.getId());

        // Assert
        assertEquals(3, result.size());

        verify(ticketRepository, times(1))
                .save(any(Ticket.class));

        verify(ticketRepository)
                .save(argThat(ticket ->
                        ticket.getTicketSequence() == 3
                ));
    }

    @Test
    void issueTickets_shouldHandleDuplicateKeyDuringConcurrentIssuance() {

        // Arrange
        when(orderRepository.findById("order-101"))
                .thenReturn(Optional.of(confirmedOrder));

        Ticket existingTicket1 = createTicket(1);
        Ticket secondTicket = createTicket(2);

        // Initial lookup: no tickets exist yet.
        // Final lookup: both tickets exist.
        when(ticketRepository.findByOrderId("order-101"))
                .thenReturn(
                        new ArrayList<>(),
                        List.of(existingTicket1, secondTicket)
                );

        // Another request creates ticket 1 first.
        doThrow(new org.springframework.dao.DuplicateKeyException(
                "Duplicate ticket sequence"
        ))
                .doAnswer(invocation -> invocation.getArgument(0))
                .when(ticketRepository)
                .save(any(Ticket.class));

        // Confirm that ticket 1 now exists.
        when(ticketRepository.findByOrderIdAndTicketSequence(
                "order-101", 1
        )).thenReturn(Optional.of(existingTicket1));

        // Act
        List<TicketResponse> result =
                ticketService.issueTickets("order-101");

        // Assert
        assertEquals(2, result.size());

        verify(ticketRepository, times(2))
                .save(any(Ticket.class));

        verify(ticketRepository)
                .findByOrderIdAndTicketSequence("order-101", 1);
    }

    private Ticket createTicket(int sequence) {

        Ticket ticket = new Ticket();

        ticket.setId("ticket-" + sequence);
        ticket.setTicketNumber("SP-TEST" + sequence);
        ticket.setQrToken("QR-TEST" + sequence);
        ticket.setOrderId("order-101");
        ticket.setUserId("user-101");
        ticket.setEventId("event-101");
        ticket.setTicketTypeId("type-101");
        ticket.setTicketSequence(sequence);
        ticket.setStatus(TicketStatus.ISSUED);

        return ticket;
    }


}