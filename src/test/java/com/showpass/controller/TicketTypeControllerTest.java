
package com.showpass.controller;

import com.showpass.config.SecurityConfig;
import com.showpass.dto.response.TicketTypeResponse;
import com.showpass.security.JwtAuthenticationFilter;
import com.showpass.security.JwtService;
import com.showpass.service.TicketTypeService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.result.MockMvcResultHandlers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = TicketTypeController.class)
@Import(SecurityConfig.class)
@AutoConfigureMockMvc
class TicketTypeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketTypeService ticketTypeService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(username = "organizer@example.com", roles = "ORGANIZER")
    void createTicketType_shouldReturnCreated() throws Exception {

        TicketTypeResponse response = new TicketTypeResponse(
                "ticket-101",
                "event-101",
                "Regular",
                "Regular admission",
                new BigDecimal("999.00"),
                500,
                500,
                0,
                5,
                true,
                Instant.now()
        );

        when(ticketTypeService.createTicketType(
                eq("event-101"),
                any(),
                eq("organizer@example.com")
        )).thenReturn(response);

        mockMvc.perform(post("/api/v1/events/event-101/ticket-types")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                {
                  "name": "Regular",
                  "description": "Regular admission",
                  "price": 999.00,
                  "totalQuantity": 500,
                  "maxPerOrder": 5
                }
                """))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isCreated());

        verify(ticketTypeService).createTicketType(
                eq("event-101"),
                any(),
                eq("organizer@example.com")
        );
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = "CUSTOMER")
    void createTicketType_shouldRejectCustomer() throws Exception {

        mockMvc.perform(post("/api/v1/events/event-101/ticket-types")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Regular",
                                  "description": "Regular admission",
                                  "price": 999.00,
                                  "totalQuantity": 500,
                                  "maxPerOrder": 5
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(ticketTypeService);
    }

    @Test
    void getTicketTypes_shouldReturnTicketTypes() throws Exception {

        TicketTypeResponse response = new TicketTypeResponse(
                "ticket-101",
                "event-101",
                "Regular",
                "Regular admission",
                new BigDecimal("999.00"),
                500,
                500,
                0,
                5,
                true,
                Instant.now()
        );

        when(ticketTypeService.getTicketTypesByEvent("event-101"))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/events/event-101/ticket-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].name").value("Regular"))
                .andExpect(jsonPath("$[0].price").value(999.00));

        verify(ticketTypeService).getTicketTypesByEvent("event-101");
    }
}
