package com.jobSifarish.admin.controller;

import com.jobSifarish.admin.service.AdminPaymentServices;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(value = "/api/admin/payment")
@CrossOrigin
@Tag(name = "Admin - Payments", description = "Admin operations for managing transactions, payments, financial overview, platform commission rates, dispute resolution, and escrow payouts")
public class AdminPaymentController {

    @Autowired
    private AdminPaymentServices paymentServices;

    @PostMapping(value = "/list")
    public ResponseEntity<String> getPaymentList(@RequestBody String requestBody) throws Exception {
        return paymentServices.getPaymentList(requestBody);
    }

    @PostMapping("/save")
    public ResponseEntity<String> saveTransaction(HttpServletRequest request, @RequestBody String requestBody) {
        return paymentServices.saveTransaction(request, requestBody);
    }

    @PostMapping("/update/status")
    public ResponseEntity<String> updateTransactionStatus(HttpServletRequest request, @RequestBody String requestBody) {
        return paymentServices.updateTransactionStatus(request, requestBody);
    }

    @Operation(summary = "Get admin payment overview metrics", description = "Retrieves aggregated financial overview: payment received (in escrow), payment processed (in 3-day hold), payment completed (disbursed), and payment pending.")
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AdminPaymentOverviewDTO>> getPaymentOverview() {
        return paymentServices.getPaymentOverview();
    }

    @Operation(summary = "Get admin payment overview metrics (alias)", description = "Alias for /overview returning payment received, processed, completed, and pending.")
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<AdminPaymentOverviewDTO>> getPaymentSummary() {
        return paymentServices.getPaymentOverview();
    }

    @Operation(summary = "Get current platform commission rate", description = "Retrieves the active global default commission percentage deducted from mentor earnings.")
    @GetMapping("/commission")
    public ResponseEntity<ApiResponse<CommissionRateDTO>> getCommissionRate() {
        return paymentServices.getCommissionRate();
    }

    @Operation(summary = "Update platform commission rate", description = "Updates the global platform default commission percentage (0.0% - 50.0%) for subsequent live mentorship payouts.")
    @PutMapping("/commission")
    public ResponseEntity<ApiResponse<CommissionRateDTO>> updateCommissionRate(@Valid @RequestBody CommissionRateDTO request) {
        return paymentServices.updateCommissionRate(request);
    }

    @Operation(summary = "Get mentor custom commission", description = "Retrieves custom commission percentage for a specific mentor, along with platform default rate.")
    @GetMapping("/mentor/{mentorUserId}/commission")
    public ResponseEntity<ApiResponse<MentorCommissionDTO>> getMentorCommission(
            @Parameter(description = "Mentor User ID (numeric or hashed)") @PathVariable String mentorUserId) {
        return paymentServices.getMentorCommission(mentorUserId);
    }

    @Operation(summary = "Update mentor custom commission", description = "Sets or updates a mentor's custom commission percentage (0.0% - 100.0%). Pass null or omit to revert to platform default.")
    @PutMapping("/mentor/{mentorUserId}/commission")
    public ResponseEntity<ApiResponse<MentorCommissionDTO>> updateMentorCommission(
            @Parameter(description = "Mentor User ID (numeric or hashed)") @PathVariable String mentorUserId,
            @Valid @RequestBody UpdateMentorCommissionRequestDTO request) {
        return paymentServices.updateMentorCommission(mentorUserId, request);
    }

    @Operation(summary = "Trigger batch disbursement of eligible escrow payouts",
               description = "Disburses funds to mentors for all sessions completed >= 3 days ago without any active learner dispute.")
    @PostMapping("/payouts/process-eligible")
    public ResponseEntity<ApiResponse<PayoutBatchResultDTO>> processEligiblePayouts() {
        return paymentServices.processEligiblePayouts();
    }

    @Operation(summary = "Manually disburse a specific mentor payout",
               description = "Admin manually releases escrow payment to mentor (dispute-free payments only).")
    @PostMapping("/payouts/{paymentId}/disburse")
    public ResponseEntity<ApiResponse<MentorPaymentItemDTO>> disburseSinglePayout(@PathVariable Long paymentId) {
        return paymentServices.disburseSinglePayout(paymentId);
    }

    @Operation(summary = "Get all disputed session payments",
               description = "Retrieves paginated list of sessions where learner raised a dispute or complaint.")
    @GetMapping("/disputes")
    public ResponseEntity<ApiResponse<List<DisputedPaymentItemDTO>>> getDisputedPayments(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return paymentServices.getDisputedPayments(pageNo, noOfRecords);
    }

    @Operation(summary = "Resolve a session dispute",
               description = "Admin resolves learner dispute with decision: RELEASE_TO_MENTOR or REFUND_TO_LEARNER.")
    @PostMapping("/disputes/{paymentId}/resolve")
    public ResponseEntity<ApiResponse<String>> resolveDispute(
            @PathVariable Long paymentId,
            @Valid @RequestBody DisputeResolutionRequestDTO request) {
        return paymentServices.resolveDispute(paymentId, request);
    }
}
