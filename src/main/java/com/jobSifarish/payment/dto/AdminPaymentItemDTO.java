package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminPaymentItemDTO {

    private Long paymentId;
    private String orderId;
    private String gatewayPaymentId;
    private String paymentPurpose;
    private String referenceId;

    private Party learner;
    private Party mentor;

    private Double sessionBaseAmount;
    private Double learnerGatewayCharge;
    private Double gatewayFeePercentage;
    private Double mentorGatewayChargeDeduction;
    private String paymentGateway;

    private Double grossAmount;
    private Double commissionPercentage;
    private Double commissionAmount;
    private Double netPayoutAmount;
    private String currency;

    private String paymentStatus;
    private String escrowStatus;
    private String disputeStatus;
    private String disputeReason;

    private Long paymentTime;
    private Long expectedPayoutDate;
    private Long disbursedAt;
    private String payoutReference;
    private String payoutMethod;
    private String payoutApprovedBy;
    private Integer payoutAttemptCount;
    private String payoutFailureReason;
    private String payoutIdempotencyKey;

    private String refundId;
    private Double refundAmount;
    private String refundStatus;
    private String refundReason;
    private Long refundRequestedAt;
    private Long refundedAt;

    private Double platformCancellationFee;
    private Double mentorCompensationAmount;
    private String cancelledByRole;

    @Getter
    @Builder
    public static class Party {
        private String userId;
        private String fullName;
        private String email;

        static Party of(UserDO user) {
            if (user == null) return null;
            return Party.builder()
                    .userId(HashIdUtil.encode(user.getUserId()))
                    .fullName(user.getFullName())
                    .email(user.getEmailAddress())
                    .build();
        }
    }

    public static AdminPaymentItemDTO from(PaymentDO p, double commissionAmount, double netAmount) {
        EscrowStatus escrow = p.getEscrowStatus();
        return AdminPaymentItemDTO.builder()
                .paymentId(p.getPaymentId())
                .orderId(p.getOrderId())
                .gatewayPaymentId(p.getTransactionId())
                .paymentPurpose(p.getPaymentPurpose() != null ? p.getPaymentPurpose().name() : null)
                .referenceId(p.getReferenceId())
                .learner(Party.of(p.getPaymentByUserDO()))
                .mentor(Party.of(p.getPaymentReceivedUserDO()))
                .sessionBaseAmount(p.getSessionBaseAmount())
                .learnerGatewayCharge(p.getLearnerGatewayCharge())
                .gatewayFeePercentage(p.getGatewayFeePercentage())
                .mentorGatewayChargeDeduction(p.getMentorGatewayChargeDeduction())
                .paymentGateway(p.getPaymentGateway())
                .grossAmount(p.getPaymentAmount())
                .commissionPercentage(p.getPlatformCommissionPercentage())
                .commissionAmount(commissionAmount)
                .netPayoutAmount(netAmount)
                .currency("INR")
                .paymentStatus(p.getPaymentStatus())
                .escrowStatus(escrow == EscrowStatus.UNKNOWN ? p.getPaymentReceivingStatus() : escrow.name())
                .disputeStatus(p.getDispute().name())
                .disputeReason(p.getDisputeReason())
                .paymentTime(p.getPaymentTime())
                .expectedPayoutDate(p.getExpectedPayoutDate())
                .disbursedAt(p.getDisbursedAt())
                .payoutReference(p.getPayoutTransactionId())
                .payoutMethod(p.getPayoutMethod())
                .payoutApprovedBy(p.getPayoutApprovedBy())
                .payoutAttemptCount(p.getPayoutAttemptCount())
                .payoutFailureReason(p.getPayoutFailureReason())
                .payoutIdempotencyKey(p.getPayoutIdempotencyKey())
                .refundId(p.getRefundId())
                .refundAmount(p.getRefundAmount())
                .refundStatus(p.getRefundStatus())
                .refundReason(p.getRefundReason())
                .refundRequestedAt(p.getRefundRequestedAt())
                .refundedAt(p.getRefundedAt())
                .platformCancellationFee(p.getPlatformCancellationFee())
                .mentorCompensationAmount(p.getMentorCompensationAmount())
                .cancelledByRole(p.getCancelledByRole())
                .build();
    }
}
