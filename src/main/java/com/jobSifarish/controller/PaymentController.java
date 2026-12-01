package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.*;
import com.jobSifarish.payment.service.PaymentAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.finance.IsFinance;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Financial operations. ADMIN only: moderators cannot see or move money.
 * Payments can no longer be created or edited by hand: they come from the payment gateway, and admins
 * can only verify, release, refund, or resolve disputes on them.
 */
@RestController
@RequestMapping("/api/admin/payment")
@RequiredArgsConstructor
@IsFinance
@Tag(name = "Admin - Payments", description = "Escrow, gateway-verified payouts, Razorpay refunds, disputes and commission")
public class PaymentController {

    private final PaymentAdminService paymentService;

    @Operation(summary = "List payments", description = "Filter by escrowStatus (HELD_IN_ESCROW, PAYOUT_HOLD, DISPUTED_ON_HOLD, REFUND_PENDING, REFUND_FAILED, REFUNDED, DISBURSED), disputeStatus, or search order/payment id / emails.")
    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<AdminPaymentItemDTO>>> listTransactions(
            @RequestParam(defaultValue = "ALL") String escrowStatus,
            @RequestParam(defaultValue = "ALL") String disputeStatus,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Payments retrieved",
                paymentService.listTransactions(escrowStatus, disputeStatus, query, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get one payment")
    @GetMapping("/transactions/{paymentId}")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> getTransaction(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success("Payment retrieved", paymentService.getTransaction(paymentId)));
    }

    @Operation(summary = "Financial overview", description = "Escrow, payout hold, disbursed, disputed, refunds and commission, computed with SQL aggregates.")
    @GetMapping({"/overview", "/summary"})
    public ResponseEntity<ApiResponse<AdminPaymentOverviewDTO>> getPaymentOverview() {
        return ResponseEntity.ok(ApiResponse.success("Payment overview retrieved", paymentService.overview()));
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

    @Operation(summary = "Verify a payment at Razorpay before paying the mentor",
            description = "Read-only. Compares the live Razorpay payment (status, amount, refunds) with our record and lists every blocker.")
    @GetMapping("/payouts/{paymentId}/verify")
    public ResponseEntity<ApiResponse<GatewayVerificationDTO>> verifyPayout(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success("Gateway verification completed", paymentService.verifyForPayout(paymentId)));
    }

    @Operation(summary = "Record a mentor payout",
            description = "After transferring the money, the admin records the bank UTR / UPI / RazorpayX reference. Re-verifies with Razorpay under a row lock; references must be unique.")
    @PostMapping("/payouts/{paymentId}/disburse")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> disbursePayout(
            @PathVariable Long paymentId,
            @Valid @RequestBody PayoutDisbursementRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Payout recorded", paymentService.disbursePayout(paymentId, request)));
    }

    @Operation(summary = "Refund a payment to the learner through Razorpay")
    @PostMapping("/transactions/{paymentId}/refund")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> refund(
            @PathVariable Long paymentId,
            @Valid @RequestBody RefundRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Refund submitted to Razorpay", paymentService.refundPayment(paymentId, request)));
    }

    @Operation(summary = "List disputed session payments")
    @GetMapping("/disputes")
    public ResponseEntity<ApiResponse<List<DisputedPaymentItemDTO>>> getDisputedPayments(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Disputed payments retrieved", paymentService.listDisputes(pageNo, noOfRecords)));
    }

    @Operation(summary = "Resolve a payment dispute",
            description = "RELEASE_TO_MENTOR returns the payment to payout hold (released later via /disburse). REFUND_TO_LEARNER issues a Razorpay refund.")
    @PostMapping("/disputes/{paymentId}/resolve")
    public ResponseEntity<ApiResponse<AdminPaymentItemDTO>> resolveDispute(
            @PathVariable Long paymentId,
            @Valid @RequestBody DisputeResolutionRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Dispute resolved", paymentService.resolveDispute(paymentId, request)));
    }
}
