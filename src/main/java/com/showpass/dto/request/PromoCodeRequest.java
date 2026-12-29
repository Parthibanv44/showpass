package com.showpass.dto.request;

import com.showpass.model.enums.DiscountType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;

public record PromoCodeRequest(

        @NotBlank
        @Size(min = 3, max = 30)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String code,

        @NotNull
        DiscountType discountType,

        @NotNull
        @DecimalMin("0.01")
        BigDecimal discountValue,

        @DecimalMin("0.01")
        BigDecimal maxDiscountAmount,

        @NotNull
        @DecimalMin("0.00")
        BigDecimal minimumOrderAmount,

        @Positive
        int maxTotalUses,

        @Positive
        int maxUsesPerUser,

        @NotNull
        Instant validFrom,

        @NotNull
        Instant expiresAt

) {}