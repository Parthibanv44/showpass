package com.showpass.model;

import com.showpass.model.base.BaseDocument;
import com.showpass.model.enums.PromoRedemptionStatus;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Document(collection = "promo_code_redemptions")
@CompoundIndex(
        name = "promo_user_lookup",
        def = "{'promoCodeId': 1, 'userId': 1}"
)
@CompoundIndex(
        name = "promo_order_unique",
        def = "{'orderId': 1}",
        unique = true
)
public class PromoCodeRedemption extends BaseDocument {

    @Indexed
    private String promoCodeId;

    @Indexed
    private String userId;

    private String eventId;

    private String orderId;

    private BigDecimal discountAmount;

    private PromoRedemptionStatus status = PromoRedemptionStatus.ACTIVE;

    private Instant releasedAt;

    public String getPromoCodeId() {
        return promoCodeId;
    }

    public void setPromoCodeId(String promoCodeId) {
        this.promoCodeId = promoCodeId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public PromoRedemptionStatus getStatus() {
        return status;
    }

    public void setStatus(PromoRedemptionStatus status) {
        this.status = status;
    }

    public Instant getReleasedAt() {
        return releasedAt;
    }

    public void setReleasedAt(Instant releasedAt) {
        this.releasedAt = releasedAt;
    }
}