package com.jobSifarish.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Admin confirmation that the mentor payout was actually transferred")
public class PayoutDisbursementRequestDTO {

    @NotBlank(message = "payoutReference is required: the bank UTR or UPI reference of the transfer")
    @Size(min = 6, max = 100, message = "payoutReference must be 6-100 characters")
    @Pattern(regexp = "[A-Za-z0-9_\\-]+", message = "payoutReference may only contain letters, digits, '-' and '_'")
    @Schema(example = "UTIBR52024112800123456")
    private String payoutReference;

    @NotBlank(message = "payoutMethod is required")
    @Pattern(regexp = "BANK_TRANSFER|UPI", message = "payoutMethod must be BANK_TRANSFER or UPI")
    @Schema(example = "BANK_TRANSFER")
    private String payoutMethod;

    @Size(max = 1000, message = "remarks cannot exceed 1000 characters")
    private String remarks;
}
