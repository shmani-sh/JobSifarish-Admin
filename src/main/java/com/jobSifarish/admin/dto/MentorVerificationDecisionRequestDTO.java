package com.jobSifarish.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload for administrator approving or rejecting a mentor verification request")
public class MentorVerificationDecisionRequestDTO {

    @NotNull(message = "isApproved must be specified (true to verify mentor, false to reject)")
    @Schema(description = "Approval decision (true = verified mentor, false = rejected)", example = "true")
    private Boolean isApproved;

    @Schema(description = "Administrative audit remarks, feedback, or rejection reason", example = "LinkedIn credentials and senior engineering experience verified successfully.")
    private String remarks;

    @DecimalMin(value = "0.0", message = "Commission percentage must be at least 0.0%")
    @DecimalMax(value = "100.0", message = "Commission percentage cannot exceed 100.0%")
    @Schema(description = "Optional custom platform commission percentage (0.0% to 100.0%) for this mentor upon approval. If omitted, platform default is retained.", example = "8.0")
    private Double customCommissionPercentage;
}
