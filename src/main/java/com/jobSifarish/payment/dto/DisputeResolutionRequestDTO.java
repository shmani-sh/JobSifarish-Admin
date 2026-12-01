package com.jobSifarish.payment.dto;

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
public class DisputeResolutionRequestDTO {

    @NotBlank(message = "Decision is required: RELEASE_TO_MENTOR or REFUND_TO_LEARNER")
    @Pattern(regexp = "RELEASE_TO_MENTOR|REFUND_TO_LEARNER", message = "Decision must be either RELEASE_TO_MENTOR or REFUND_TO_LEARNER")
    private String decision;

    @NotBlank(message = "Admin notes are required to resolve a dispute (kept in the audit log)")
    @Size(max = 1000, message = "Admin notes cannot exceed 1000 characters")
    private String adminNotes;
}
