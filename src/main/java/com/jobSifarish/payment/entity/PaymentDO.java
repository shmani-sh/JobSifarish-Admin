package com.jobSifarish.payment.entity;

import com.jobSifarish.enums.PaymentPurpose;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Locale;
import java.util.Set;

/**
 * A learner payment held by the platform (shared table {@code paymentdo}).
 * Status columns keep the string values the user application writes; use {@link #getEscrowStatus()} /
 * {@link #getDispute()} for typed access inside the admin service.
 */
@Getter
@Setter
@Table(name = "paymentdo")
@Entity
public class PaymentDO {

    /** Gateway payment statuses that mean the learner's money was actually captured. */
    public static final Set<String> CAPTURED_STATUSES = Set.of("SUCCESS", "CAPTURED", "PAID", "COMPLETED");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO paymentByUserDO;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO paymentReceivedUserDO;

    private Long paymentTime;
    private double paymentAmount; // Gross amount paid by learner (INR)
    private String transactionId; // Razorpay payment id (pay_...)
    private String orderId;       // Razorpay order id (order_...)

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private PaymentPurpose paymentPurpose = PaymentPurpose.LIVE_SESSION;

    @Column(length = 100)
    private String referenceId; // e.g. encrypted sessionId

    @OneToOne(fetch = FetchType.LAZY)
    private MessageDO messageDO;

    private String paymentStatus; // "SUCCESS", "PENDING", "REFUNDED", ...

    @Column(columnDefinition = "varchar(255) default 'HELD_IN_ESCROW'")
    private String paymentReceivingStatus = EscrowStatus.HELD_IN_ESCROW.dbValue();

    // --- ITEMIZED CHECKOUT & MULTI-GATEWAY BREAKDOWN (v2.1.0) ---

    @Column(name = "session_base_amount")
    private Double sessionBaseAmount;

    @Column(name = "learner_gateway_charge")
    private Double learnerGatewayCharge = 0.0;

    @Column(name = "gateway_fee_percentage")
    private Double gatewayFeePercentage = 2.36;

    @Column(name = "mentor_gateway_charge_deduction")
    private Double mentorGatewayChargeDeduction = 0.0;

    @Column(name = "payment_gateway", length = 30)
    private String paymentGateway = "RAZORPAY";

    // --- ESCROW & COMMISSION ---

    @Column(name = "platform_commission_percentage")
    private Double platformCommissionPercentage = 10.0;

    @Column(name = "platform_commission_amount")
    private Double platformCommissionAmount = 0.0;

    @Column(name = "net_payout_amount")
    private Double netPayoutAmount = 0.0;

    @Column(name = "expected_payout_date")
    private Long expectedPayoutDate; // end of the post-session hold window

    @Column(name = "disbursed_at")
    private Long disbursedAt;

    @Column(name = "payout_transaction_id", length = 100)
    private String payoutTransactionId; // real bank UTR / UPI / RazorpayX reference entered by the approving admin

    @Column(name = "payout_attempt_count")
    private Integer payoutAttemptCount = 0;

    @Column(name = "payout_failure_reason", length = 500)
    private String payoutFailureReason;

    @Column(name = "payout_idempotency_key", length = 100)
    private String payoutIdempotencyKey;

    @Column(name = "payout_method", length = 30)
    private String payoutMethod;

    @Column(name = "payout_approved_by")
    private String payoutApprovedBy;

    @Column(name = "payout_remarks", length = 1000)
    private String payoutRemarks;

    @Column(name = "dispute_status", length = 50)
    private String disputeStatus = DisputeStatus.NONE.name();

    @Column(name = "dispute_reason", length = 1000)
    private String disputeReason;

    @Column(name = "dispute_raised_at")
    private Long disputeRaisedAt;

    /** Set once when a dispute waits too long and admins are alerted. */
    @Column(name = "dispute_escalated_at")
    private Long disputeEscalatedAt;

    // --- REFUNDS (issued through the payment gateway) ---

    @Column(name = "refund_id", length = 100)
    private String refundId; // Razorpay refund id (rfnd_...)

    @Column(name = "refund_amount")
    private Double refundAmount;

    @Column(name = "refund_requested_at")
    private Long refundRequestedAt;

    @Column(name = "refunded_at")
    private Long refundedAt;

    @Column(name = "refund_status", length = 30)
    private String refundStatus = "NONE";

    @Column(name = "refund_reason", length = 500)
    private String refundReason;

    @Column(name = "refund_initiated_at")
    private Long refundInitiatedAt;

    @Column(name = "refund_completed_at")
    private Long refundCompletedAt;

    @Column(name = "platform_cancellation_fee")
    private Double platformCancellationFee = 0.0;

    @Column(name = "mentor_compensation_amount")
    private Double mentorCompensationAmount = 0.0;

    @Column(name = "cancelled_by_role", length = 30)
    private String cancelledByRole;

    // --- ACTUAL GATEWAY FEE ---

    @Column(name = "gateway_fee_actual")
    private Double gatewayFeeActual;

    @Column(name = "gateway_tax_actual")
    private Double gatewayTaxActual;

    @Column(name = "payment_method", length = 30)
    private String paymentMethod;

    @Column(name = "international_payment")
    private Boolean internationalPayment;

    @Column(name = "gateway_fee_checked_at")
    private Long gatewayFeeCheckedAt;

    public EscrowStatus getEscrowStatus() {
        return EscrowStatus.fromDb(paymentReceivingStatus);
    }

    public void setEscrowStatus(EscrowStatus status) {
        this.paymentReceivingStatus = status.dbValue();
    }

    public DisputeStatus getDispute() {
        return DisputeStatus.fromDb(disputeStatus);
    }

    public void setDispute(DisputeStatus status) {
        this.disputeStatus = status.name();
    }

    public boolean isCaptured() {
        return paymentStatus != null && CAPTURED_STATUSES.contains(paymentStatus.trim().toUpperCase(Locale.ROOT));
    }
}
