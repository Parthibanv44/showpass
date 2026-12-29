package com.showpass.model;

import com.showpass.model.base.BaseDocument;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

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
}