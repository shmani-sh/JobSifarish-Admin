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
@Schema(description = "Response details confirming payment verification and automatic order fulfillment")
public class PaymentVerificationResponseDTO {

    @Schema(description = "Whether the payment signature was successfully verified", example = "true")
    private Boolean verified;

    @Schema(description = "Internal database payment transaction primary key ID", example = "1052")
    private Long paymentId;

    @Schema(description = "Payment purpose", example = "LIVE_SESSION")
    private PaymentPurpose purpose;

    @Schema(description = "Reference ID of the fulfilled platform service", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String referenceId;

    @Schema(description = "Session ID alias if purpose was LIVE_SESSION", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String sessionId;

    @Schema(description = "Razorpay order ID", example = "order_9A33XWu170gUtm")
    private String orderId;

    @Schema(description = "Razorpay payment ID", example = "pay_29QQoUBi66xm2f")
    private String razorpayPaymentId;

    @Schema(description = "Amount paid in Rupees", example = "500.0")
    private Double amount;

    @Schema(description = "Currency", example = "INR")
    private String currency;

    @Schema(description = "Payment transaction status", example = "SUCCESS")
    private String paymentStatus;

    @Schema(description = "Escrow / disbursement status to mentor", example = "Completed")
    private String paymentReceivingStatus;

    @Schema(description = "Payment epoch timestamp", example = "1730282400000")
    private Long paymentTime;

    @Schema(description = "Generated Google Meet link if purpose is LIVE_SESSION", example = "https://meet.google.com/abc-defg-hij")
    private String meetingUrl;

    @Schema(description = "Updated live session status if purpose is LIVE_SESSION", example = "CONFIRMED")
    private String sessionStatus;

    @Schema(description = "Fulfillment outcome message", example = "Payment verified and live session confirmed successfully")
    private String message;
}
