package com.jobSifarish.payment.otp;

import io.swagger.v3.oas.annotations.media.Schema;

/** Where the phone confirmation of a mentor's payout account stands. Never contains the code. */
@Schema(description = "Phone confirmation (one-time code) of a mentor's current payout account")
public record PayoutAccountOtpStatusDTO(
        String mentorUserId,
        String mentorName,
        @Schema(description = "Registered phone number, to call the mentor") String mentorPhone,
        @Schema(description = "Masked e-mail the code goes to") String sentTo,
        @Schema(description = "The mentor's current payout account") Long accountId,
        @Schema(description = "Masked bank account / UPI ID") String account,
        @Schema(description = "PENDING, VERIFIED or FAILED") String accountStatus,
        @Schema(description = "Latest code: NONE, ACTIVE, VERIFIED, EXPIRED, LOCKED (too many wrong tries) or REPLACED") String codeStatus,
        Long codeSentAt,
        Long codeExpiresAt,
        @Schema(description = "Wrong tries left for the active code") Integer triesLeft,
        @Schema(description = "Staff member who sent the latest code") String sentBy,
        @Schema(description = "Comment given when the latest code was sent") String comment,
        @Schema(description = "Codes sent in the current cooldown window") int codesSentRecently,
        @Schema(description = "Most codes in one window") int maxCodes,
        @Schema(description = "Window length in minutes") long cooldownMinutes,
        @Schema(description = "When the next code may be sent; null = now") Long nextCodeAllowedAt) {
}
