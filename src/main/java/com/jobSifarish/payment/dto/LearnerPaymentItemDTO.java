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
@Schema(description = "Learner payment transaction details and receipt")
public class LearnerPaymentItemDTO {

    @Schema(description = "Payment ID in DB", example = "1052")
    private Long paymentId;

    @Schema(description = "Session hash ID", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String sessionId;

    @Schema(description = "Session Topic", example = "Java Spring Boot System Design")
    private String topic;

    @Schema(description = "Mentor details")
    private SessionUserDTO mentor;

    @Schema(description = "Total amount paid in INR", example = "1000.0")
    private Double amount;

    @Schema(description = "Currency", example = "INR")
    private String currency;

    @Schema(description = "Payment status", example = "SUCCESS")
    private String paymentStatus;

    @Schema(description = "Escrow protection status", example = "HELD_IN_ESCROW")
    private String escrowStatus;

    @Schema(description = "Status message", example = "Payment confirmed. Funds are held safely in escrow by JobSifarish until session completion.")
    private String statusMessage;

    @Schema(description = "Razorpay order ID", example = "order_EKwxw5R3p4xZp")
    private String orderId;

    @Schema(description = "Razorpay payment transaction ID", example = "pay_29QQoUBi66xm2f")
    private String transactionId;

    @Schema(description = "Payment timestamp", example = "1730282400000")
    private Long paidAt;

    @Schema(description = "Scheduled start time", example = "1730286000000")
    private Long sessionScheduledTime;

    @Schema(description = "Session duration minutes", example = "60")
    private int sessionDurationMinutes;

    @Schema(description = "Current session status", example = "CONFIRMED")
    private SessionStatus sessionStatus;

    @Schema(description = "Google Meet Link", example = "https://meet.google.com/abc-defg-hij")
    private String meetingUrl;

    @Schema(description = "Whether learner can raise a complaint/dispute on this session", example = "true")
    private Boolean canRaiseDispute;

    @Schema(description = "Dispute status if raised", example = "NONE")
    private String disputeStatus;
}
