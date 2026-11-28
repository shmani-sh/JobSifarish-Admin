package com.jobSifarish.job.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Request payload for reporting a fraudulent, spam, or abusive job posting.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for reporting a job posting")
public class JobReportRequestDTO {

    @NotBlank(message = "Report reason / comments cannot be empty")
    @Size(max = 500, message = "Comments cannot exceed 500 characters")
    @Schema(description = "Explanation or reason for reporting the job", example = "Fraudulent job asking for monetary deposit before interview")
    private String comments;
}
