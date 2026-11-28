package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.enums.PaymentPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Standardized response details for an initialized payment order")
public class PaymentOrderResponseDTO {

    @Schema(description = "Payment purpose", example = "LIVE_SESSION")
    private PaymentPurpose purpose;

    @Schema(description = "Reference ID of the item being purchased", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String referenceId;

    @Schema(description = "Session ID alias if purpose is LIVE_SESSION", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String sessionId;

    @Schema(description = "Unique Razorpay Order ID to pass to checkout SDK", example = "order_EKwxw5R3p4xZp")
    private String orderId;

    @Schema(description = "Order amount in INR (Rupees)", example = "500.0")
    private Double amount;

    @Schema(description = "Order amount in paise (Rupees * 100) required by Razorpay SDK", example = "50000")
    private Long amountInPaise;

    @Schema(description = "Currency code", example = "INR")
    private String currency;

    @Schema(description = "Unique internal merchant receipt identifier", example = "rcpt_sess_100_1730278400000")
    private String receipt;

    @Schema(description = "Public Razorpay Key ID for client SDK initialization", example = "rzp_test_YourKeyHere")
    private String razorpayKeyId;

    @Schema(description = "Whether the item is 100% free and requires zero gateway transaction", example = "false")
    private Boolean isFree;
}
