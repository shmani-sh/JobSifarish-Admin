package com.jobSifarish.job.dto;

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
public class JobReportDecisionRequestDTO {

    @NotBlank(message = "Decision is required: DISMISS, RESOLVE, CLOSE_JOB or REMOVE_JOB")
    @Pattern(regexp = "(?i)DISMISS|RESOLVE|CLOSE_JOB|REMOVE_JOB",
            message = "Decision must be one of DISMISS, RESOLVE, CLOSE_JOB, REMOVE_JOB")
    @Schema(description = "DISMISS (report invalid), RESOLVE (handled, job stays), CLOSE_JOB (stop applications), REMOVE_JOB (soft-delete posting)",
            example = "REMOVE_JOB")
    private String decision;

    @NotBlank(message = "Admin remarks are mandatory for audit trails")
    @Size(max = 2000, message = "Admin remarks cannot exceed 2000 characters")
    private String adminRemarks;
}
