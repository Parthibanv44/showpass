package com.showpass.model;

import com.showpass.model.base.BaseDocument;
import com.showpass.model.enums.DiscountType;
import jakarta.validation.constraints.*;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Document(collection = "promo_codes")
@CompoundIndex(
        name = "event_promo_code_unique",
        def = "{'eventId': 1, 'code': 1}",
        unique = true
)
public class PromoCode extends BaseDocument {

    @NotBlank
    private String eventId;

    @NotBlank
    private String code;

    @NotNull
    private DiscountType discountType;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal discountValue;

    @DecimalMin("0.01")
    private BigDecimal maxDiscountAmount;

    @NotNull
    @DecimalMin("0.00")
    private BigDecimal minimumOrderAmount = BigDecimal.ZERO;

    @Positive
    private int maxTotalUses;

    @Positive
    private int maxUsesPerUser;

    @Min(0)
    private int usedCount = 0;

    @NotNull
    private Instant validFrom;

    @NotNull
    private Instant expiresAt;

    private boolean active = true;

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public DiscountType getDiscountType() {
        return discountType;
    }

    public void setDiscountType(DiscountType discountType) {
        this.discountType = discountType;
    }

    public BigDecimal getDiscountValue() {
        return discountValue;
    }

    public void setDiscountValue(BigDecimal discountValue) {
        this.discountValue = discountValue;
    }

    public BigDecimal getMaxDiscountAmount() {
        return maxDiscountAmount;
    }

    public void setMaxDiscountAmount(BigDecimal maxDiscountAmount) {
        this.maxDiscountAmount = maxDiscountAmount;
    }

    public BigDecimal getMinimumOrderAmount() {
        return minimumOrderAmount;
    }

    public void setMinimumOrderAmount(BigDecimal minimumOrderAmount) {
        this.minimumOrderAmount = minimumOrderAmount;
    }

    public int getMaxTotalUses() {
        return maxTotalUses;
    }

    public void setMaxTotalUses(int maxTotalUses) {
        this.maxTotalUses = maxTotalUses;
    }

    public int getMaxUsesPerUser() {
        return maxUsesPerUser;
    }

    public void setMaxUsesPerUser(int maxUsesPerUser) {
        this.maxUsesPerUser = maxUsesPerUser;
    }

    public int getUsedCount() {
        return usedCount;
    }

    public void setUsedCount(int usedCount) {
        this.usedCount = usedCount;
    }

    public Instant getValidFrom() {
        return validFrom;
    }

    public void setValidFrom(Instant validFrom) {
        this.validFrom = validFrom;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}