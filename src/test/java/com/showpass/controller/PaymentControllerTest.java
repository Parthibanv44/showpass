
package com.showpass.controller;

import com.showpass.config.SecurityConfig;
import com.showpass.dto.request.MockPaymentRequest;
import com.showpass.dto.request.PaymentRequest;
import com.showpass.dto.response.PaymentResponse;
import com.showpass.model.enums.PaymentStatus;
import com.showpass.security.JwtAuthenticationFilter;
import com.showpass.service.PaymentService;
import com.showpass.security.JwtService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.context.support.WithMockUser.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
@Import(SecurityConfig.class)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

//    @MockitoBean
//    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JwtService jwtService;


    private PaymentResponse createPaymentResponse() {
        return new PaymentResponse(
                "payment-123",
                "order-123",
                "SP_PAY_test123",
                "MOCK",
                new BigDecimal("1998.00"),
                "INR",
                PaymentStatus.CREATED,
                "MOCK_TXN_123",
                "http://localhost:3000/mock-checkout/SP_PAY_test123",
                Instant.now().plusSeconds(600),
                Instant.now()
        );
    }


    @Test
    @WithMockUser(
            username = "customer@example.com",
            roles = "CUSTOMER"
    )
    void shouldInitiatePayment() throws Exception {

        when(paymentService.initiatePayment(
                any(PaymentRequest.class),
                eq("customer@example.com")
        )).thenReturn(createPaymentResponse());

        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                {
                    "orderId": "order-123"
                }
                """))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(handler().handlerType(PaymentController.class))
                .andExpect(handler().methodName("initiatePayment"))
                .andExpect(status().isCreated());

        verify(paymentService).initiatePayment(
                any(PaymentRequest.class),
                eq("customer@example.com")
        );
    }

}
