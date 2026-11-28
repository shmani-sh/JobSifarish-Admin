package com.jobSifarish.payment.entity;

import com.jobSifarish.enums.PaymentPurpose;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Table(name = "paymentdo")
@Entity
public class PaymentDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO paymentByUserDO;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO paymentReceivedUserDO;

    private Long paymentTime;
    private double paymentAmount; // Gross amount paid by learner
    private String transactionId;
    private String orderId;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private PaymentPurpose paymentPurpose = PaymentPurpose.LIVE_SESSION;

    @Column(length = 100)
    private String referenceId; // Encrypted or numeric reference ID (e.g. sessionId, resumeId, subscriptionId)

    @OneToOne(fetch = FetchType.LAZY)
    private MessageDO messageDO;

    private String paymentStatus; // e.g. "SUCCESS", "PENDING", "REFUNDED"

    @Column(columnDefinition = "varchar(255) default 'HELD_IN_ESCROW'")
    private String paymentReceivingStatus = "HELD_IN_ESCROW"; // "HELD_IN_ESCROW", "SESSION_COMPLETED_PAYMENT_PROCESSING", "PAYMENT_RECEIVED", "DISBURSED", "DISPUTED_ON_HOLD"

    // --- ESCROW & COMMISSION SETTINGS ---

    @Column(name = "platform_commission_percentage")
    private Double platformCommissionPercentage = 10.0; // Default 10% platform charge

    @Column(name = "platform_commission_amount")
    private Double platformCommissionAmount = 0.0; // Deducted platform fee amount

    @Column(name = "net_payout_amount")
    private Double netPayoutAmount = 0.0; // Amount payable/paid to mentor after fee deduction

    @Column(name = "expected_payout_date")
    private Long expectedPayoutDate; // 3 days after session completion

    @Column(name = "disbursed_at")
    private Long disbursedAt; // Exact timestamp when payout was released to mentor

    @Column(name = "payout_transaction_id", length = 100)
    private String payoutTransactionId; // Admin bank/UPI transfer reference ID to mentor

    @Column(name = "dispute_status", length = 50)
    private String disputeStatus = "NONE"; // "NONE", "RAISED", "RESOLVED"

    @Column(name = "dispute_reason", length = 1000)
    private String disputeReason;

    // Backward compatibility aliases for legacy callers
    public UserDO getPaymentRecievedUserDO() {
        return paymentReceivedUserDO;
    }

    public void setPaymentRecievedUserDO(UserDO user) {
        this.paymentReceivedUserDO = user;
    }

    public String getPaymentRecievingStatus() {
        return paymentReceivingStatus;
    }

    public void setPaymentRecievingStatus(String status) {
        this.paymentReceivingStatus = status;
    }
}
