package com.jobSifarish.controller;

import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dto.RemarksRequestDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.payment.dao.MentorPayoutAccountDAO;
import com.jobSifarish.payment.dto.*;
import com.jobSifarish.payment.entity.MentorPayoutAccountDO;
import com.jobSifarish.payment.report.PaymentReportService;
import com.jobSifarish.payment.report.PaymentOutcome;
import com.jobSifarish.payment.report.ReportPeriod;
import com.jobSifarish.payment.service.GatewayFeeService;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.payment.service.PayoutAccountAdminService;
import com.jobSifarish.payment.service.PayoutAccountVerifier;
import com.jobSifarish.security.AdminActor;
import com.jobSifarish.security.CurrentAdmin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.finance.IsFinance;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Financial operations. ADMIN and FINANCE only: OPERATIONS, SUPPORT, and COMPLIANCE cannot see or move money.
 * Payments can no longer be created or edited by hand: they come from the payment gateway, and admins
 * can only verify, release, refund, or resolve disputes on them.
 */
@RestController
@RequestMapping("/api/admin/payment")
@RequiredArgsConstructor
@IsFinance
@Tag(name = "Admin - Payments", description = "Escrow, gateway verification/payouts (Cashfree), refunds, disputes, gateway fees, payout KYC review, policy settings, and mentor wallet dues")
public class PaymentController {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final PaymentAdminService paymentService;
    private final GatewayFeeService gatewayFeeService;
    private final PayoutAccountAdminService payoutAccountAdminService;
    private final PayoutAccountVerifier payoutAccountVerifier;
    private final MentorPayoutAccountDAO mentorPayoutAccountDAO;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService adminAuditService;
    private final PaymentReportService paymentReportService;

    @Operation(summary = "List payments", description = "Filter by escrowStatus (HELD_IN_ESCROW, PAYOUT_HOLD, DISPUTED_ON_HOLD, "
            + "REFUND_PENDING, REFUND_FAILED, REFUNDED, DISBURSED), disputeStatus, search (order/payment id, emails), payment date "
            + "(period, or from/to in IST), one mentor, one learner, or gateway. Newest first.")
    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<AdminPaymentItemDTO>>> listTransactions(
            @RequestParam(defaultValue = "ALL") String escrowStatus,
            @RequestParam(defaultValue = "ALL") String disputeStatus,
            @RequestParam(required = false) String query,
            @Parameter(description = "Payment date: " + ReportPeriod.ALLOWED + "; empty = any date")
            @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = "Only this mentor's payments (user id from the admin API)")
            @RequestParam(required = false) String mentorUserId,
            @Parameter(description = "Only this learner's payments (user id from the admin API)")
            @RequestParam(required = false) String learnerUserId,
            @Parameter(description = "Only this gateway, e.g. CASHFREE")
            @RequestParam(required = false) String gateway,
            @Parameter(description = "Only payments with one of these outcomes: " + PaymentOutcome.ALLOWED + " (comma-separated or repeated)")
            @RequestParam(required = false) List<String> outcome,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        ReportPeriod paidIn = period == null && from == null && to == null
                ? null : ReportPeriod.resolve(period, from, to, "ALL");
        var criteria = paymentService.transactionCriteria(escrowStatus, disputeStatus, query, paidIn,
                PaymentReportService.userIdOf(mentorUserId, "mentorUserId"),
                PaymentReportService.userIdOf(learnerUserId, "learnerUserId"), gateway, PaymentOutcome.parse(outcome));
        return ResponseEntity.ok(ApiResponse.page("Payments retrieved",
                paymentService.listTransactions(criteria, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get one payment")
    @GetMapping("/transactions/{paymentId}")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> getTransaction(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success("Payment retrieved", paymentService.getTransaction(paymentId)));
    }

    @Operation(summary = "Financial overview", description = "Escrow, payout hold, disbursed, disputed, refunds and commission "
            + "(all time / right now). Add period, or from/to (IST), to also get periodSummary: money that moved in that period.")
    @GetMapping({"/overview", "/summary"})
    public ResponseEntity<ApiResponse<AdminPaymentOverviewDTO>> getPaymentOverview(
            @Parameter(description = ReportPeriod.ALLOWED)
            @RequestParam(required = false) String period,
            @Parameter(description = ReportPeriod.FROM_HELP) @RequestParam(required = false) String from,
            @Parameter(description = ReportPeriod.TO_HELP) @RequestParam(required = false) String to,
            @Parameter(description = "Narrow periodSummary to these outcomes: " + PaymentOutcome.ALLOWED)
            @RequestParam(required = false) List<String> outcome) {
        AdminPaymentOverviewDTO overview = paymentService.overview();
        if (period != null || from != null || to != null) {
            overview.setPeriodSummary(paymentReportService.summary(ReportPeriod.resolve(period, from, to, "MONTH"), PaymentOutcome.parse(outcome)));
        }
        return ResponseEntity.ok(ApiResponse.success("Payment overview retrieved", overview));
    }

    @Operation(summary = "Gateway fee reconciliation",
            description = "Gateway fee collected from learners vs. the actual fee kept by the gateway, for payments between from and to (IST dates, inclusive; default: current month to today).")
    @GetMapping("/gateway-fees")
    public ResponseEntity<ApiResponse<GatewayFeeReportDTO>> gatewayFees(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate today = LocalDate.now(IST);
        LocalDate start = from != null ? from : today.withDayOfMonth(1);
        LocalDate end = to != null ? to : today;
        if (end.isBefore(start)) {
            throw BusinessException.badRequest("'to' must not be before 'from'");
        }
        long fromMillis = start.atStartOfDay(IST).toInstant().toEpochMilli();
        long toMillis = end.plusDays(1).atStartOfDay(IST).toInstant().toEpochMilli() - 1;
        return ResponseEntity.ok(ApiResponse.success("Gateway fee reconciliation",
                gatewayFeeService.report(fromMillis, toMillis)));
    }

    @Operation(summary = "Get platform commission rate")
    @GetMapping("/commission")
    public ResponseEntity<ApiResponse<CommissionRateDTO>> getCommissionRate() {
        return ResponseEntity.ok(ApiResponse.success("Commission rate retrieved", paymentService.getCommissionRate()));
    }

    @Operation(summary = "Update platform commission rate (0-50%)")
    @PutMapping("/commission")
    public ResponseEntity<ApiResponse<CommissionRateDTO>> updateCommissionRate(@Valid @RequestBody CommissionRateDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Commission rate updated", paymentService.updateCommissionRate(request)));
    }

    @Operation(summary = "Get mentor commission")
    @GetMapping("/mentor/{mentorUserId}/commission")
    public ResponseEntity<ApiResponse<MentorCommissionDTO>> getMentorCommission(
            @Parameter(description = "Mentor user id (encrypted or numeric) or email") @PathVariable String mentorUserId) {
        return ResponseEntity.ok(ApiResponse.success("Mentor commission retrieved", paymentService.getMentorCommission(mentorUserId)));
    }

    @Operation(summary = "Set or clear mentor custom commission (0-50%, null = platform default)")
    @PutMapping("/mentor/{mentorUserId}/commission")
    public ResponseEntity<ApiResponse<MentorCommissionDTO>> updateMentorCommission(
            @PathVariable String mentorUserId,
            @Valid @RequestBody UpdateMentorCommissionRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Mentor commission updated", paymentService.updateMentorCommission(mentorUserId, request)));
    }

    @Operation(summary = "Payouts ready for release",
            description = "Completed sessions whose hold period has ended, payment captured, and no open dispute. Nothing is paid automatically.")
    @GetMapping("/payouts/eligible")
    public ResponseEntity<ApiResponse<List<AdminPaymentItemDTO>>> listEligiblePayouts(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Payouts ready for admin verification and release",
                paymentService.listEligiblePayouts(pageNo, noOfRecords)));
    }

    @Operation(summary = "Verify a payment at the gateway before paying the mentor",
            description = "Read-only. Compares the live Cashfree payment status, amount, and refunds with our record and lists every blocker.")
    @GetMapping("/payouts/{paymentId}/verify")
    public ResponseEntity<ApiResponse<GatewayVerificationDTO>> verifyPayout(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success("Gateway verification completed", paymentService.verifyForPayout(paymentId)));
    }

    @Operation(summary = "Record a mentor payout",
            description = "After transferring the money, the admin records the bank UTR / UPI reference. Re-verifies with the payment gateway under a row lock; references must be unique.")
    @PostMapping("/payouts/{paymentId}/disburse")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> disbursePayout(
            @PathVariable Long paymentId,
            @Valid @RequestBody PayoutDisbursementRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Payout recorded", paymentService.disbursePayout(paymentId, request)));
    }

    @Operation(summary = "Refund a payment to the learner through the payment gateway (Cashfree)")
    @PostMapping("/transactions/{paymentId}/refund")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> refund(
            @PathVariable Long paymentId,
            @Valid @RequestBody RefundRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Refund submitted to gateway", paymentService.refundPayment(paymentId, request)));
    }

    @Operation(summary = "List disputed session payments")
    @GetMapping("/disputes")
    public ResponseEntity<ApiResponse<List<DisputedPaymentItemDTO>>> getDisputedPayments(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Disputed payments retrieved", paymentService.listDisputes(pageNo, noOfRecords)));
    }

    @Operation(summary = "Resolve a payment dispute",
            description = "RELEASE_TO_MENTOR returns the payment to payout hold (released later via /disburse). REFUND_TO_LEARNER issues a gateway refund (Cashfree).")
    @PostMapping("/disputes/{paymentId}/resolve")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> resolveDispute(
            @PathVariable Long paymentId,
            @Valid @RequestBody DisputeResolutionRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Dispute resolved", paymentService.resolveDispute(paymentId, request)));
    }

    // ---------------------------------------------------------------- v2.1.0 policy, audit, requeue, payout KYC & dues

    @Operation(summary = "Get platform payment & cancellation policy settings")
    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<PlatformSettingsDTO>> getPlatformSettings() {
        return ResponseEntity.ok(ApiResponse.success("Platform settings retrieved", paymentService.getPlatformSettings()));
    }

    @Operation(summary = "Update platform payment & cancellation policy settings")
    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<PlatformSettingsDTO>> updatePlatformSettings(
            @Valid @RequestBody PlatformSettingsDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Platform settings updated", paymentService.updatePlatformSettings(request)));
    }

    @Operation(summary = "View chronological payment lifecycle audit logs")
    @GetMapping("/transactions/{paymentId}/audit-logs")
    public ResponseEntity<ApiResponse<List<PaymentAuditLogDTO>>> getPaymentAuditLogs(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success("Payment audit logs retrieved", paymentService.getPaymentAuditLogs(paymentId)));
    }

    @Operation(summary = "Reconcile a pending refund immediately with Cashfree")
    @PostMapping("/transactions/{paymentId}/reconcile-refund")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> reconcileRefund(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success("Refund reconciled", paymentService.manualReconcileRefund(paymentId)));
    }

    @Operation(summary = "Requeue a failed or reversed payout back to PAYOUT_HOLD")
    @PostMapping("/payouts/{paymentId}/requeue")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> requeueFailedPayout(
            @PathVariable Long paymentId,
            @Valid @RequestBody RemarksRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Payout requeued", paymentService.requeueFailedPayout(paymentId, request.getRemarks())));
    }

    @Operation(summary = "Inspect mentor's masked payout account & KYC verification status")
    @GetMapping("/mentor/{mentorUserId}/payout-account")
    public ResponseEntity<ApiResponse<MentorPayoutAccountAdminDTO>> getMentorPayoutAccount(
            @Parameter(description = "Mentor user id (encrypted or numeric) or email") @PathVariable String mentorUserId) {
        return ResponseEntity.ok(ApiResponse.success("Mentor payout account retrieved", paymentService.getMentorPayoutAccount(mentorUserId)));
    }

    @Operation(summary = "Payout accounts waiting for verification",
            description = "Masked primary payout accounts waiting for verification, with bank registered name match indicator.")
    @GetMapping("/payout-accounts/pending")
    public ResponseEntity<ApiResponse<List<AdminPayoutAccountDTO>>> pendingPayoutAccounts() {
        return ResponseEntity.ok(ApiResponse.success("Pending payout accounts retrieved", payoutAccountAdminService.list("PENDING")));
    }

    @Operation(summary = "Payout accounts by verification status",
            description = "status = PENDING (primary accounts waiting for a decision), VERIFIED or FAILED. Numbers are masked.")
    @GetMapping("/payout-accounts")
    public ResponseEntity<ApiResponse<List<AdminPayoutAccountDTO>>> payoutAccounts(
            @RequestParam(defaultValue = "PENDING") String status) {
        try {
            return ResponseEntity.ok(ApiResponse.success("Payout accounts retrieved", payoutAccountAdminService.list(status)));
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest(e.getMessage());
        }
    }

    @Operation(summary = "One payout account, for approval",
            description = "While unverified (PENDING or FAILED), fullDetails holds the unmasked bank account number, UPI ID and PAN for KYC review; once VERIFIED it is omitted. Unverified views are written to payment_audit_logs.")
    @GetMapping("/payout-accounts/{accountId}")
    public ResponseEntity<ApiResponse<AdminPayoutAccountDTO>> payoutAccountForApproval(@PathVariable Long accountId) {
        AdminActor admin = currentAdmin.actor();
        AdminPayoutAccountDTO view = payoutAccountAdminService.viewForApproval(accountId, admin, System.currentTimeMillis())
                .orElseThrow(() -> BusinessException.notFound("Payout account not found"));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(ApiResponse.success("Payout account retrieved", view));
    }

    @Operation(summary = "Reveal full details of a payout account",
            description = "Returns unmasked bank account number, UPI ID and PAN for support/KYC verification. Requires a reason and writes a flushed audit record first.")
    @PostMapping("/payout-accounts/{accountId}/reveal")
    public ResponseEntity<ApiResponse<PayoutAccountDetailsDTO>> revealPayoutAccount(
            @PathVariable Long accountId,
            @Valid @RequestBody RevealPayoutDetailsRequestDTO request) {
        AdminActor admin = currentAdmin.actor();
        PayoutAccountDetailsDTO details = payoutAccountAdminService.reveal(accountId, admin, request.getReason(), System.currentTimeMillis())
                .orElseThrow(() -> BusinessException.notFound("Payout account not found"));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(ApiResponse.success("Payout account details retrieved", details));
    }

    @Operation(summary = "Approve a payout account now",
            description = "Marks the payout account VERIFIED at once, ending the 24-hour wait so payouts can start now, and sets it as the mentor's primary payout destination. No second account-added e-mail. To confirm with the mentor first, use the one-time code endpoints under /mentor/{mentorUserId}/payout-account/otp.")
    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/payout-accounts/{accountId}/verify")
    public ResponseEntity<ApiResponse<AdminPayoutAccountDTO>> verifyPayoutAccount(
            @PathVariable Long accountId,
            @Valid @RequestBody(required = false) VerifyPayoutAccountRequestDTO request) {
        MentorPayoutAccountDO existing = mentorPayoutAccountDAO.findById(accountId)
                .orElseThrow(() -> BusinessException.notFound("Payout account not found"));
        String prevStatus = existing.getVerificationStatus();
        boolean prevPrimary = existing.isPrimary();
        String notes = request != null ? request.getAdminNotes() : null;
        AdminActor admin = currentAdmin.actor();
        MentorPayoutAccountDO updated = payoutAccountVerifier.verifyManually(accountId, admin, notes, System.currentTimeMillis());
        adminAuditService.record("PAYOUT_ACCOUNT_VERIFIED_MANUALLY", AuditTarget.PAYMENT, accountId,
                AdminAuditService.snapshot("verificationStatus", prevStatus, "isPrimary", prevPrimary),
                AdminAuditService.snapshot("verificationStatus", updated.getVerificationStatus(), "isPrimary", updated.isPrimary()),
                notes);
        return ResponseEntity.ok(ApiResponse.success("Payout account verified", PayoutAccountAdminService.toAdminView(updated)));
    }

    @Operation(summary = "Reject a payout account manually",
            description = "Marks a PENDING payout account FAILED with a reason, clears its primary flag, records audit logs, and notifies the mentor.")
    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/payout-accounts/{accountId}/reject")
    public ResponseEntity<ApiResponse<AdminPayoutAccountDTO>> rejectPayoutAccount(
            @PathVariable Long accountId,
            @Valid @RequestBody RejectPayoutAccountRequestDTO request) {
        AdminActor admin = currentAdmin.actor();
        MentorPayoutAccountDO updated = payoutAccountVerifier.rejectManually(
                accountId, admin, request.getReason(), System.currentTimeMillis());
        return ResponseEntity.ok(ApiResponse.success("Payout account rejected", PayoutAccountAdminService.toAdminView(updated)));
    }

    @Operation(summary = "List mentors with outstanding penalty/gateway dues")
    @GetMapping("/dues")
    public ResponseEntity<ApiResponse<List<MentorDueItemDTO>>> listMentorsWithPendingDues(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Mentors with pending dues retrieved", paymentService.listMentorsWithPendingDues(pageNo, noOfRecords)));
    }

    @Operation(summary = "View mentor wallet dues & ledger history")
    @GetMapping("/mentor/{mentorUserId}/wallet")
    public ResponseEntity<ApiResponse<MentorWalletSummaryDTO>> getMentorWallet(
            @Parameter(description = "Mentor user id (encrypted or numeric) or email") @PathVariable String mentorUserId,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.success("Mentor wallet retrieved", paymentService.getMentorWalletSummary(mentorUserId, pageNo, noOfRecords)));
    }

    @Operation(summary = "Waive full or partial pending dues for a mentor")
    @PostMapping("/mentor/{mentorUserId}/waive-dues")
    public ResponseEntity<ApiResponse<MentorWalletSummaryDTO>> waiveMentorDues(
            @Parameter(description = "Mentor user id (encrypted or numeric) or email") @PathVariable String mentorUserId,
            @Valid @RequestBody WaiveDuesRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Mentor dues updated", paymentService.waiveMentorDues(mentorUserId, request)));
    }
}
