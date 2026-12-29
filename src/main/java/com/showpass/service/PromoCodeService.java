package com.showpass.service;

import com.showpass.dto.request.PromoCodeRequest;
import com.showpass.dto.request.PromoCodeValidationRequest;
import com.showpass.dto.response.PromoCodeRedemptionResponse;
import com.showpass.dto.response.PromoCodeResponse;
import com.showpass.dto.response.PromoCodeValidationResponse;

import java.math.BigDecimal;
import java.util.List;

public interface PromoCodeService {

    PromoCodeResponse createPromoCode(
            String eventId,
            PromoCodeRequest request,
            String organizerEmail
    );

    List<PromoCodeResponse> getPromoCodesByEvent(
            String eventId,
            String organizerEmail
    );

    PromoCodeValidationResponse validatePromoCode(
            PromoCodeValidationRequest request,
            String userEmail
    );

    PromoCodeRedemptionResponse redeemPromoCode(
            String eventId,
            String code,
            String orderId,
            BigDecimal orderAmount,
            String userEmail
    );

    boolean releasePromoCodeRedemption(String orderId);
}