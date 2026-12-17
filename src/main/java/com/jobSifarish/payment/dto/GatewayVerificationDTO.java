package com.jobSifarish.payment.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** Result of checking our payment record against the live gateway payment (Razorpay, Paytm or Cashfree) before releasing money. */
@Getter
@Builder
public class GatewayVerificationDTO {
    private Long paymentId;
    private String paymentGateway;
    private String orderId;
    private String gatewayPaymentId;
    private String gatewayStatus;
    private Double gatewayAmount;
    private Double gatewayAmountRefunded;
    private Double recordedAmount;
    private Double expectedNetPayout;
    private boolean amountMatches;
    private boolean eligibleForPayout;
    /** Human-readable reasons why the payout cannot be released yet (empty when eligible). */
    private List<String> blockers;
}
