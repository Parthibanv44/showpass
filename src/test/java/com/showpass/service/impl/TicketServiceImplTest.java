package com.showpass.service.impl;

import com.showpass.dto.response.TicketResponse;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Order;
import com.showpass.model.Ticket;
import com.showpass.model.User;
import com.showpass.model.enums.OrderStatus;
import com.showpass.model.enums.TicketStatus;
import com.showpass.repository.OrderRepository;
import com.showpass.repository.TicketRepository;
import com.showpass.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
                        List.of(),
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