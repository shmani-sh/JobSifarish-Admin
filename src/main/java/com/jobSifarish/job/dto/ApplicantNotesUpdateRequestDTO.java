package com.jobSifarish.job.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request DTO to add or update internal recruiter notes on a job application")
public class ApplicantNotesUpdateRequestDTO {

    @NotBlank(message = "Recruiter notes cannot be blank")
    @Schema(description = "Internal notes or remarks entered by the recruiter or administrator", example = "Cleared technical screen, strong problem solving skills. Scheduled for HR discussion.")
    private String notes;
}
