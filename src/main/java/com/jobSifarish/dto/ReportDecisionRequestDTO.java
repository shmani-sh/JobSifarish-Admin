package com.jobSifarish.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDecisionRequestDTO {

    @NotBlank(message = "Decision is required: DISMISS, RESOLVE, WARN_USER or SUSPEND_USER")
    @Pattern(regexp = "(?i)DISMISS|RESOLVE|WARN_USER|SUSPEND_USER",
            message = "Decision must be one of DISMISS, RESOLVE, WARN_USER, SUSPEND_USER")
    @Schema(description = "Moderation decision: DISMISS, RESOLVE, WARN_USER, SUSPEND_USER", example = "RESOLVE")
    private String decision;

    @NotBlank(message = "Admin remarks are mandatory for audit trails")
    @Size(max = 2000, message = "Admin remarks cannot exceed 2000 characters")
    @Schema(description = "Administrative remarks justifying the decision", example = "Parties reached an amicable settlement in the dispute thread.")
    private String adminRemarks;
}
