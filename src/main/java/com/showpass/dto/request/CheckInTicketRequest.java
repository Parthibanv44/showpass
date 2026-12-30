package com.showpass.dto.request;

import jakarta.validation.constraints.NotBlank;

public record CheckInTicketRequest(
        @NotBlank(message = "QR token is required")
        String qrToken
) {}