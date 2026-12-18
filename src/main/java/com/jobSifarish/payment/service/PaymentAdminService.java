package com.jobSifarish.payment.service;

import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.specification.criteria.PaymentCriteria;
import com.jobSifarish.payment.dto.*;
// import com.jobSifarish.payment.gateway.PaytmAdminGateway;
import com.jobSifarish.session.entity.LiveSessionDO;
import org.springframework.data.domain.Page;

import java.util.List;

public interface PaymentAdminService {

    String COMMISSION_PERCENTAGE_KEY = "COMMISSION_PERCENTAGE";
    String GATEWAY_FEE_PERCENTAGE_KEY = "GATEWAY_FEE_PERCENTAGE";
    String ESCROW_HOLD_HOURS_KEY = "ESCROW_HOLD_HOURS";
    String CANCEL_GRACE_MINUTES_KEY = "CANCEL_GRACE_MINUTES";
    String MAX_RESCHEDULES_KEY = "MAX_RESCHEDULES";
    String MAX_ACTIVE_UNPAID_KEY = "MAX_ACTIVE_UNPAID_SESSIONS";
    String MAX_STRIKES_30D_KEY = "MAX_STRIKES_30D";

    double DEFAULT_COMMISSION_PERCENTAGE = 10.0;
    double MAX_COMMISSION_PERCENTAGE = 50.0;
    double DEFAULT_GATEWAY_FEE_PERCENTAGE = 2.36;
    double MAX_GATEWAY_FEE_PERCENTAGE = 25.0;

    // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
    // void setPaytmGateway(PaytmAdminGateway paytmGateway);

    /**
     * Filters for the transaction list and the payments CSV. Statuses are checked here (400 when unknown);
     * {@code paidIn} null means any date.
     */
    PaymentCriteria transactionCriteria(String escrowStatus, String disputeStatus, String query, ReportPeriod paidIn,
                                        Long mentorUserId, Long learnerUserId, String gateway,
                                        java.util.Set<com.jobSifarish.payment.report.PaymentOutcome> outcomes);

    Page<AdminPaymentItemDTO> listTransactions(PaymentCriteria criteria, int pageNo, int noOfRecords);

    AdminPaymentItemDTO getTransaction(Long paymentId);

    AdminPaymentOverviewDTO overview();

    Page<AdminPaymentItemDTO> listEligiblePayouts(int pageNo, int noOfRecords);

    Page<DisputedPaymentItemDTO> listDisputes(int pageNo, int noOfRecords);

    GatewayVerificationDTO verifyForPayout(Long paymentId);

    AdminPaymentItemDTO disbursePayout(Long paymentId, PayoutDisbursementRequestDTO request);

    AdminPaymentItemDTO requeueFailedPayout(Long paymentId, String remarks);

    AdminPaymentItemDTO resolveDispute(Long paymentId, DisputeResolutionRequestDTO request);

    AdminPaymentItemDTO refundPayment(Long paymentId, RefundRequestDTO request);

    void startPayoutHold(LiveSessionDO session);

    boolean refundForCancelledSession(LiveSessionDO session, String reason);

    AdminPaymentItemDTO manualReconcileRefund(Long paymentId);

    void reconcileRefund(Long paymentId);

    CommissionRateDTO getCommissionRate();

    CommissionRateDTO updateCommissionRate(CommissionRateDTO request);

    MentorCommissionDTO getMentorCommission(String mentorUserId);

    MentorCommissionDTO updateMentorCommission(String mentorUserId, UpdateMentorCommissionRequestDTO request);

    double defaultCommissionPercentage();

    PlatformSettingsDTO getPlatformSettings();

    PlatformSettingsDTO updatePlatformSettings(PlatformSettingsDTO request);

    List<PaymentAuditLogDTO> getPaymentAuditLogs(Long paymentId);

    MentorPayoutAccountAdminDTO getMentorPayoutAccount(String mentorUserId);

    Page<MentorDueItemDTO> listMentorsWithPendingDues(int pageNo, int noOfRecords);

    MentorWalletSummaryDTO getMentorWalletSummary(String mentorUserId, int pageNo, int noOfRecords);

    MentorWalletSummaryDTO waiveMentorDues(String mentorUserId, WaiveDuesRequestDTO request);
}
