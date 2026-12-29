package com.showpass.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record PromoCodeValidationRequest(

        @NotBlank
        String eventId,

        @NotBlank
        String code,

        @NotNull
        @DecimalMin("0.01")
        BigDecimal orderAmount

) {}