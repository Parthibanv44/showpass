package com.showpass.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record PromoCodeRedemptionResponse(
        String id,
        String promoCodeId,
        String orderId,
        String code,
        BigDecimal discountAmount,
        Instant redeemedAt
) {}