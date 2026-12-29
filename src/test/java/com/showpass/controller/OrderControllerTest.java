
package com.showpass.controller;

import com.showpass.config.SecurityConfig;
import com.showpass.dto.request.OrderRequest;
import com.showpass.dto.response.OrderResponse;
import com.showpass.model.enums.OrderStatus;
import com.showpass.security.JwtService;
import com.showpass.service.OrderService;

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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = OrderController.class)
@Import(SecurityConfig.class)
@AutoConfigureMockMvc
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private OrderResponse createSampleOrderResponse() {
        return new OrderResponse(
                "order-123",
                "reservation-123",
                "user-123",
                "event-123",
                "ticket-type-123",
                2,
                new BigDecimal("999.00"),
                new BigDecimal("1998.00"),
                BigDecimal.ZERO,
                null,
                null,
                new BigDecimal("1998.00"),
                "INR",
                OrderStatus.PENDING,
                null,
                Instant.now()
        );
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = "CUSTOMER")
    void createOrder_shouldReturnCreated() throws Exception {

        OrderResponse response = createSampleOrderResponse();

        when(orderService.createOrder(
                any(OrderRequest.class),
                eq("customer@example.com")
        )).thenReturn(response);

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": "reservation-101"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("order-123"))
                .andExpect(jsonPath("$.reservationId").value("reservation-123"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(1998.00))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(orderService).createOrder(
                any(OrderRequest.class),
                eq("customer@example.com")
        );
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = "CUSTOMER")
    void getMyOrders_shouldReturnOrders() throws Exception {

        OrderResponse response = createSampleOrderResponse();

        when(orderService.getMyOrders("customer@example.com"))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/orders/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value("order-123"))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        verify(orderService).getMyOrders("customer@example.com");
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = "CUSTOMER")
    void getOrderById_shouldReturnOrder() throws Exception {

        OrderResponse response = createSampleOrderResponse();

        when(orderService.getOrderById(
                "order-101",
                "customer@example.com"
        )).thenReturn(response);

        mockMvc.perform(get("/api/v1/orders/order-101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("order-123"))
                .andExpect(jsonPath("$.reservationId").value("reservation-123"))
                .andExpect(jsonPath("$.totalAmount").value(1998.00));

        verify(orderService).getOrderById(
                "order-101",
                "customer@example.com"
        );
    }

    @Test
    @WithMockUser(username = "organizer@example.com", roles = "ORGANIZER")
    void createOrder_shouldRejectOrganizer() throws Exception {

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": "reservation-101"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(orderService);
    }
}
