package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.jobSifarish.enums.PaymentPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Universal request payload to create a Razorpay payment order for any platform service")
public class CreatePaymentOrderRequestDTO {

    @Schema(description = "Payment purpose/type across the platform", example = "LIVE_SESSION")
    @Builder.Default
    private PaymentPurpose purpose = PaymentPurpose.LIVE_SESSION;

    @Schema(description = "36-char encrypted reference ID of the target item (e.g. Session ID, Resume ID, Plan ID)", example = "413e1144-8846-52bb-b1da-58479ba54321")
    @JsonAlias({"sessionId", "refId", "itemId"})
    private String referenceId;

    @Schema(description = "Convenience field for session payment (alias for referenceId)", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String sessionId;

    @Schema(description = "Optional notes or custom metadata for transaction logging", example = "Payment for 60-min system design mentorship")
    private String notes;

    /**
     * Resolves the target reference ID whether passed in 'referenceId' or 'sessionId'
     */
    public String resolveReferenceId() {
        if (referenceId != null && !referenceId.trim().isEmpty()) {
            return referenceId.trim();
        }
        if (sessionId != null && !sessionId.trim().isEmpty()) {
            return sessionId.trim();
        }
        return null;
    }
}
