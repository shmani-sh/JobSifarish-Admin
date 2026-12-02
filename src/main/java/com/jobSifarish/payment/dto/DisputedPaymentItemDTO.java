package com.jobSifarish.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisputedPaymentItemDTO {
    private Long paymentId;
    private String sessionId;
    private String topic;
    private String learnerEmail;
    private String learnerName;
    private String mentorEmail;
    private String mentorName;
    private Double sessionBaseAmount;
    private Double learnerGatewayCharge;
    private String paymentGateway;
    private Double paymentAmount;
    private Double platformCommissionAmount;
    private Double netPayoutAmount;
    private String disputeStatus;
    private String disputeReason;
    private String paymentReceivingStatus;
    private Long paymentTime;
    private Long expectedPayoutDate;
}
