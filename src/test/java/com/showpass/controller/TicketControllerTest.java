package com.showpass.controller;

import com.showpass.config.SecurityConfig;
import com.showpass.dto.response.TicketResponse;
import com.showpass.model.enums.TicketStatus;
import com.showpass.service.QrCodeService;
import com.showpass.service.TicketService;
import com.showpass.security.JwtService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = TicketController.class)
@Import(SecurityConfig.class)
class TicketControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketService ticketService;

    @MockitoBean
    private QrCodeService qrCodeService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(
            username = "customer@example.com",
            roles = "CUSTOMER"
    )
    void getMyTickets_shouldReturnCustomerTickets() throws Exception {

        TicketResponse ticket = new TicketResponse(
                "ticket-101",
                "SP-TEST101",
                "QR-TEST101",
                "order-101",
                "user-101",
                "event-101",
                "type-101",
                TicketStatus.ISSUED,
                Instant.now(),
                null
        );

        when(ticketService.getMyTickets("customer@example.com"))
                .thenReturn(List.of(ticket));

        mockMvc.perform(get("/api/v1/tickets/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ticket-101"))
                .andExpect(jsonPath("$[0].ticketNumber").value("SP-TEST101"))
                .andExpect(jsonPath("$[0].status").value("ISSUED"));

        verify(ticketService).getMyTickets("customer@example.com");
    }

    @Test
    @WithMockUser(
            username = "customer@example.com",
            roles = "CUSTOMER"
    )
    void getTicketById_shouldReturnTicketDetails() throws Exception {

        TicketResponse ticket = new TicketResponse(
                "ticket-101",
                "SP-TEST101",
                "QR-TEST101",
                "order-101",
                "user-101",
                "event-101",
                "type-101",
                TicketStatus.ISSUED,
                Instant.now(),
                null
        );

        when(ticketService.getTicketById(
                "ticket-101",
                "customer@example.com"
        )).thenReturn(ticket);

        mockMvc.perform(get("/api/v1/tickets/ticket-101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("ticket-101"))
                .andExpect(jsonPath("$.ticketNumber").value("SP-TEST101"))
                .andExpect(jsonPath("$.status").value("ISSUED"));

        verify(ticketService).getTicketById(
                "ticket-101",
                "customer@example.com"
        );
    }

    @Test
    @WithMockUser(
            username = "customer@example.com",
            roles = "CUSTOMER"
    )
    void getTicketQrCode_shouldReturnPngImage() throws Exception {

        TicketResponse ticket = new TicketResponse(
                "ticket-101",
                "SP-TEST101",
                "QR-TEST101",
                "order-101",
                "user-101",
                "event-101",
                "type-101",
                TicketStatus.ISSUED,
                Instant.now(),
                null
        );

        byte[] qrImage = new byte[]{1, 2, 3, 4};

        when(ticketService.getTicketById(
                "ticket-101",
                "customer@example.com"
        )).thenReturn(ticket);

        when(qrCodeService.generateQrCode(
                "QR-TEST101",
                300,
                300
        )).thenReturn(qrImage);

        mockMvc.perform(get("/api/v1/tickets/ticket-101/qr"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(qrImage));

        verify(qrCodeService).generateQrCode(
                "QR-TEST101",
                300,
                300
        );
    }

    @Test
    void getMyTickets_shouldRejectUnauthenticatedRequest() throws Exception {

        mockMvc.perform(get("/api/v1/tickets/my"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(ticketService);
    }
}