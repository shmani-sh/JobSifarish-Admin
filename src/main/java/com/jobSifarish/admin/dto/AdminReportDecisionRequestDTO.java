package com.jobSifarish.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminReportDecisionRequestDTO {

    @NotNull(message = "Decision cannot be null")
    @Schema(description = "Moderation decision: DISMISS, RESOLVE, WARN_USER, SUSPEND_USER", example = "RESOLVE")
    private String decision;

    @NotBlank(message = "Admin remarks are mandatory for audit trails")
    @Schema(description = "Administrative remarks justifying the decision", example = "Parties reached an amicable settlement in the dispute thread.")
    private String adminRemarks;
}
