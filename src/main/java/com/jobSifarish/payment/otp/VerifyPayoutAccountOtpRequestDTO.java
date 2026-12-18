package com.jobSifarish.payment.otp;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VerifyPayoutAccountOtpRequestDTO {

    @Schema(description = "The 6-digit code the mentor read out", example = "482913")
    @NotBlank(message = "Enter the code the mentor received")
    private String otp;
}
