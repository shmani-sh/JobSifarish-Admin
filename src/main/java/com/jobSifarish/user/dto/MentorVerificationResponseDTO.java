package com.jobSifarish.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Response payload after submitting mentor verification request")
public class MentorVerificationResponseDTO {

    @Schema(description = "Encrypted request ID", example = "523e1144-8846-52bb-b1da-58479ba54999")
    private String requestId;

    @Schema(description = "Encoded public user ID", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String userId;

    @Schema(description = "Application review status", example = "PENDING")
    private String status;

    @Schema(description = "Candidate remarks or pitch")
    private String remarks;

    @Schema(description = "Timestamp when application was submitted")
    private Long requestedTime;
}
