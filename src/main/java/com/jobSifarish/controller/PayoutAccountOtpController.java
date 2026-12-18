package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.AdminPayoutAccountDTO;
import com.jobSifarish.payment.otp.PayoutAccountOtpService;
import com.jobSifarish.payment.otp.PayoutAccountOtpStatusDTO;
import com.jobSifarish.payment.otp.SendPayoutAccountOtpRequestDTO;
import com.jobSifarish.payment.otp.VerifyPayoutAccountOtpRequestDTO;
import com.jobSifarish.payment.service.PayoutAccountAdminService;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.annotation.finance.IsFinance;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Confirm a mentor's new payout account by phone with a one-time code, so it becomes active at once instead of
 * after the 24-hour wait. Works on the mentor's current payout account while it is PENDING. ADMIN and FINANCE only.
 */
@RestController
@RequestMapping("/api/admin/payment/mentor/{mentorUserId}/payout-account/otp")
@RequiredArgsConstructor
@IsFinance
@Tag(name = "Admin - Payout account phone confirmation",
        description = "Send a one-time code to the mentor, the mentor reads it out, staff enter it: the payout account is active at once")
public class PayoutAccountOtpController {

    private static final String MENTOR_ID = "Mentor user id from the admin API (encoded or numeric) or e-mail";

    private final PayoutAccountOtpService otpService;
    private final CurrentAdmin currentAdmin;

    @Operation(summary = "Phone confirmation status",
            description = "The mentor's current payout account, their phone number to call, and the latest code: status, expiry, tries left, "
                    + "and when the next code may be sent. Never shows the code.")
    @GetMapping
    public ResponseEntity<ApiResponse<PayoutAccountOtpStatusDTO>> status(
            @Parameter(description = MENTOR_ID) @PathVariable String mentorUserId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Payout account confirmation status",
                        otpService.status(mentorUserId, System.currentTimeMillis())));
    }

    @Operation(summary = "Send a code to the mentor",
            description = "E-mails a 6-digit code (valid 10 minutes, 3 wrong tries) to the mentor for their current PENDING payout account, "
                    + "with your comment kept in the audit log. A new code cancels the previous one. At most 3 codes in 30 minutes and "
                    + "one per minute (429 otherwise). 409 when the account is not waiting for confirmation.")
    @PostMapping
    public ResponseEntity<ApiResponse<PayoutAccountOtpStatusDTO>> send(
            @Parameter(description = MENTOR_ID) @PathVariable String mentorUserId,
            @Valid @RequestBody SendPayoutAccountOtpRequestDTO request) {
        PayoutAccountOtpStatusDTO status = otpService.send(mentorUserId, request.getComment(), currentAdmin.actor(),
                System.currentTimeMillis());
        return ResponseEntity.ok(ApiResponse.success("Code sent to the mentor's e-mail " + status.sentTo(), status));
    }

    @Operation(summary = "Enter the code the mentor read out",
            description = "Right code: the payout account is VERIFIED and payouts can start at once. Wrong code: 400 with the tries left; "
                    + "after 3 wrong tries the code is blocked and a new one must be sent.")
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<AdminPayoutAccountDTO>> verify(
            @Parameter(description = MENTOR_ID) @PathVariable String mentorUserId,
            @Valid @RequestBody VerifyPayoutAccountOtpRequestDTO request) {
        var account = otpService.verify(mentorUserId, request.getOtp(), currentAdmin.actor(), System.currentTimeMillis());
        return ResponseEntity.ok(ApiResponse.success("Payout account confirmed and active",
                PayoutAccountAdminService.toAdminView(account)));
    }
}
