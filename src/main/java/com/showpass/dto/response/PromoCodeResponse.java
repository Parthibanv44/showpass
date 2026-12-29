package com.showpass.dto.response;

import com.showpass.model.enums.DiscountType;

import java.math.BigDecimal;
import java.time.Instant;

public record PromoCodeResponse(

        String id,
        String eventId,
        String code,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal maxDiscountAmount,
        BigDecimal minimumOrderAmount,
        int maxTotalUses,
        int maxUsesPerUser,
        int usedCount,
        Instant validFrom,
        Instant expiresAt,
        boolean active,
        Instant createdAt

) {}