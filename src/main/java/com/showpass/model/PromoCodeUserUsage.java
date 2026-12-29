package com.showpass.model;

import com.showpass.model.base.BaseDocument;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "promo_code_user_usage")
@CompoundIndex(
        name = "promo_user_usage_unique",
        def = "{'promoCodeId': 1, 'userId': 1}",
        unique = true
)
public class PromoCodeUserUsage extends BaseDocument {

    @NotBlank
    private String promoCodeId;

    @NotBlank
    private String userId;

    @Min(0)
    private int usedCount = 0;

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

    public int getUsedCount() {
        return usedCount;
    }

    public void setUsedCount(int usedCount) {
        this.usedCount = usedCount;
    }
}