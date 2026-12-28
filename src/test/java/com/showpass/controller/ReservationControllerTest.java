
package com.showpass.controller;

import com.showpass.dto.request.ReservationRequest;
import com.showpass.dto.response.ReservationResponse;
import com.showpass.model.enums.ReservationStatus;
import com.showpass.security.JwtService;
import com.showpass.service.ReservationService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ReservationController.class)
@Import(com.showpass.config.SecurityConfig.class)
@AutoConfigureMockMvc
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReservationService reservationService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void createReservation_shouldReturn201() throws Exception {

        ReservationResponse response = new ReservationResponse(
                "reservation-123",
                "user-123",
                "event-123",
                "ticket-123",
                2,
                ReservationStatus.ACTIVE,
                Instant.now().plusSeconds(600),
                Instant.now()
        );

        when(reservationService.createReservation(
                any(ReservationRequest.class),
                eq("customer@example.com")
        )).thenReturn(response);

        mockMvc.perform(post("/api/v1/reservations")
                        .with(user("customer@example.com").roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "ticketTypeId": "ticket-123",
                                    "quantity": 2
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("reservation-123"))
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void getMyReservations_shouldReturn200() throws Exception {

        when(reservationService.getMyReservations(
                "customer@example.com"
        )).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/reservations/my")
                        .with(user("customer@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void cancelReservation_shouldReturn204() throws Exception {

        doNothing().when(reservationService).cancelReservation(
                "reservation-123",
                "customer@example.com"
        );

        mockMvc.perform(delete("/api/v1/reservations/reservation-123")
                        .with(user("customer@example.com").roles("CUSTOMER")))
                .andExpect(status().isNoContent());
    }

    @Test
    void anonymousUser_shouldReceive401() throws Exception {

        mockMvc.perform(get("/api/v1/reservations/my"))
                .andExpect(status().isUnauthorized());
    }
}
