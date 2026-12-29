
package com.showpass.controller;

import com.showpass.dto.request.MockPaymentRequest;
import com.showpass.dto.request.PaymentRequest;
import com.showpass.dto.response.PaymentResponse;
import com.showpass.service.PaymentService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // Initiate payment for an order
    @PostMapping
    public ResponseEntity<PaymentResponse> initiatePayment(
            @Valid @RequestBody PaymentRequest request,
            Authentication authentication
    ) {
        PaymentResponse response = paymentService.initiatePayment(
                request,
                authentication.getName()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Get payment by ID
    @GetMapping("/{paymentId}")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @PathVariable String paymentId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                paymentService.getPaymentById(
                        paymentId,
                        authentication.getName()
                )
        );
    }

    // Get payment by reference
    @GetMapping("/reference/{paymentReference}")
    public ResponseEntity<PaymentResponse> getPaymentByReference(
            @PathVariable String paymentReference,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                paymentService.getPaymentByReference(
                        paymentReference,
                        authentication.getName()
                )
        );
    }

    // Simulate mock gateway payment result
    @PostMapping("/{paymentReference}/mock")
    public ResponseEntity<PaymentResponse> processMockPayment(
            @PathVariable String paymentReference,
            @Valid @RequestBody MockPaymentRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                paymentService.processMockPayment(
                        paymentReference,
                        request,
                        authentication.getName()
                )
        );
    }
}
