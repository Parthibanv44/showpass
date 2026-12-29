
package com.showpass.service.impl;

import com.showpass.dto.response.PromoCodeRedemptionResponse;
import com.showpass.service.PromoCodeService;

import com.mongodb.MongoException;

import org.springframework.stereotype.Service;

@Service
public class PromoCodeRedemptionRetryService {

    private static final int MAX_ATTEMPTS = 3;

    private final PromoCodeService promoCodeService;

    public PromoCodeRedemptionRetryService(
            PromoCodeService promoCodeService
    ) {
        this.promoCodeService = promoCodeService;
    }

    public PromoCodeRedemptionResponse redeemWithRetry(
            String eventId,
            String code,
            String orderId,
            java.math.BigDecimal orderAmount,
            String userEmail
    ) {

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {
                // Calls the Spring-managed transactional service.
                return promoCodeService.redeemPromoCode(
                        eventId,
                        code,
                        orderId,
                        orderAmount,
                        userEmail
                );

            } catch (RuntimeException exception) {

                boolean transientError = isTransientTransactionError(
                        exception
                );

                if (!transientError || attempt == MAX_ATTEMPTS) {
                    throw exception;
                }

                try {
                    Thread.sleep(50L * attempt);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(
                            "Promo redemption retry interrupted",
                            interruptedException
                    );
                }
            }
        }

        throw new IllegalStateException(
                "Promo redemption could not be completed"
        );
    }

    private boolean isTransientTransactionError(Throwable exception) {

        Throwable current = exception;

        while (current != null) {

            if (current instanceof MongoException mongoException
                    && mongoException.hasErrorLabel(
                    MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL
            )) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}
