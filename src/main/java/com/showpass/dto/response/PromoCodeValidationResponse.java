package com.showpass.dto.response;

import java.math.BigDecimal;

public record PromoCodeValidationResponse(

        boolean valid,
        String message,
        String code,
        BigDecimal originalAmount,
        BigDecimal discountAmount,
        BigDecimal finalAmount

) {}