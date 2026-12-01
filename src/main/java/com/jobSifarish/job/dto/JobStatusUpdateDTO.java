package com.jobSifarish.job.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Admin moderation status change for a job posting")
public class JobStatusUpdateDTO {

    @NotBlank(message = "Status is required (ACTIVE, CLOSED, ARCHIVED, DELETED)")
    @Schema(description = "Target status: ACTIVE, CLOSED, ARCHIVED, DELETED", example = "CLOSED")
    private String status;

    @NotBlank(message = "Remarks are required for job moderation (shown to the poster and kept in the audit log)")
    @Size(max = 1000, message = "Remarks cannot exceed 1000 characters")
    private String remarks;
}
