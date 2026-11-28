package com.jobSifarish.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionDisputeRequestDTO {

    @NotBlank(message = "Dispute reason is required (e.g., MENTOR_ABSENT, TECHNICAL_ISSUE, INCOMPLETE_SESSION, UNPROFESSIONAL_BEHAVIOR)")
    @Size(max = 200, message = "Reason cannot exceed 200 characters")
    private String reason;

    @Size(max = 1000, message = "Description cannot exceed 1000 characters")
    private String description;
}
