package com.jobSifarish.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionDisputeResponseDTO {
    private Long paymentId;
    private String sessionId;
    private String sessionTopic;
    private String disputeStatus;
    private String paymentReceivingStatus;
    private String disputeReason;
    private Long disputeRaisedAt;
    private Double amountOnHold;
    private String message;
}
