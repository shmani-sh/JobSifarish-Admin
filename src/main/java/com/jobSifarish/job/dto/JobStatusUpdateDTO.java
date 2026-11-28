package com.jobSifarish.job.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Moderation status update request for a job posting")
public class JobStatusUpdateDTO {

    @NotBlank(message = "Status is required (ACTIVE, FLAGGED, SUSPENDED, CLOSED, DELETED)")
    @Schema(description = "Target status", example = "SUSPENDED")
    private String status;

    @Schema(description = "Admin audit remarks or reason for action", example = "Reported as fraudulent company posting")
    private String remarks;
}