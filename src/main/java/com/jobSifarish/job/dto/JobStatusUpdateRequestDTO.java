package com.jobSifarish.job.dto;

import com.jobSifarish.enums.JobStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.*;

/**
 * Request payload for updating the status of a job posting directly.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for updating job status")
public class JobStatusUpdateRequestDTO {

    @NotNull(message = "Job status is required (ACTIVE, CLOSED, ARCHIVED, DELETED)")
    @Schema(description = "Target job status enum", example = "CLOSED", allowableValues = {"ACTIVE", "CLOSED", "ARCHIVED", "DELETED"})
    private JobStatus status;

    @Schema(description = "Optional reason or remarks for changing job status (e.g., 'Position filled successfully', 'Budget postponed')", example = "Position filled successfully")
    private String remarks;

    public void setStatus(String statusStr) {
        this.status = JobStatus.fromString(statusStr);
    }

    public void setStatus(JobStatus status) {
        this.status = status;
    }
}
