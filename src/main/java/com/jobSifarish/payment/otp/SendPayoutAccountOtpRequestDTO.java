package com.jobSifarish.payment.otp;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SendPayoutAccountOtpRequestDTO {

    @Schema(description = "Why the account is being confirmed (kept in the audit log)", example = "Mentor called support, wants payouts today")
    @NotBlank(message = "A comment is required")
    @Size(min = 5, max = 500, message = "Comment must be 5 to 500 characters")
    private String comment;
}
