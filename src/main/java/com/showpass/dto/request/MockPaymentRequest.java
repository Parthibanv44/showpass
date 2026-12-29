
package com.showpass.dto.request;

import jakarta.validation.constraints.NotNull;

public class MockPaymentRequest {

    @NotNull(message = "Payment success result is required")
    private Boolean success;

    private String failureReason;

    public Boolean getSuccess() {
        return success;
    }

    public void setSuccess(Boolean success) {
        this.success = success;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }
}
