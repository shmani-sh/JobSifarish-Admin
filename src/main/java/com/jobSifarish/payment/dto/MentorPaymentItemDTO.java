package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.session.dto.SessionUserDTO;
import com.jobSifarish.session.enums.SessionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Mentor payment transaction details including escrow status and commission deductions")
public class MentorPaymentItemDTO {

    @Schema(description = "Payment transaction ID in DB", example = "1052")
    private Long paymentId;

    @Schema(description = "Session hash ID", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String sessionId;

    @Schema(description = "Session Topic", example = "Java Spring Boot System Design")
    private String topic;

    @Schema(description = "Learner summary details")
    private SessionUserDTO learner;

    @Schema(description = "Gross amount paid by learner in INR", example = "1000.0")
    private Double amount;

    @Schema(description = "Gross amount alias", example = "1000.0")
    private Double grossAmount;

    @Schema(description = "Platform commission / charge percentage deducted by admin", example = "10.0")
    private Double commissionPercentage;

    @Schema(description = "Platform commission amount deducted in INR", example = "100.0")
    private Double commissionDeductionAmount;

    @Schema(description = "Net earnings disbursed/payable to mentor", example = "900.0")
    private Double netPayoutAmount;

    @Schema(description = "Currency", example = "INR")
    private String currency;

    @Schema(description = "Gateway payment status", example = "SUCCESS")
    private String paymentStatus;

    @Schema(description = "Payout lifecycle status: PAID_BY_LEARNER, SESSION_COMPLETED_PAYMENT_PROCESSING, PAYMENT_RECEIVED, DISPUTED_ON_HOLD", example = "PAID_BY_LEARNER")
    private String payoutStatus;

    @Schema(description = "Clear human-readable explanation of current payout state", example = "Learner has paid ₹1000.00. Payment is secured and held in escrow by JobSifarish.")
    private String payoutStatusMessage;

    @Schema(description = "Expected date/timestamp when payout will be processed (3 days after session completion)", example = "1730541600000")
    private Long expectedPayoutDate;

    @Schema(description = "Formatted expected payout date", example = "2026-11-02 18:00")
    private String expectedPayoutDateFormatted;

    @Schema(description = "Exact timestamp when payment was released to mentor bank account", example = "1730541600000")
    private Long disbursedAt;

    @Schema(description = "Admin bank/UPI payout reference ID", example = "payout_bank_transfer_99281")
    private String payoutTransactionId;

    @Schema(description = "Learner dispute status on this session", example = "NONE")
    private String disputeStatus;

    @Schema(description = "Razorpay order ID", example = "order_EKwxw5R3p4xZp")
    private String orderId;

    @Schema(description = "Razorpay payment transaction ID", example = "pay_29QQoUBi66xm2f")
    private String transactionId;

    @Schema(description = "Timestamp when learner completed payment", example = "1730282400000")
    private Long paidAt;

    @Schema(description = "Session scheduled start time", example = "1730286000000")
    private Long sessionScheduledTime;

    @Schema(description = "Session duration in minutes", example = "60")
    private int sessionDurationMinutes;

    @Schema(description = "Session status", example = "CONFIRMED")
    private SessionStatus sessionStatus;
}
