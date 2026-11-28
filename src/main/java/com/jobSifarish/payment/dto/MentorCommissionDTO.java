package com.jobSifarish.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Mentor commission percentage details")
public class MentorCommissionDTO {

    @Schema(description = "Encrypted 36-char mentor user ID", example = "413e1144-8846-52bb-b1da-58479ba54321")
    private String mentorUserId;

    @Schema(description = "Mentor full name", example = "Aarav Sharma")
    private String mentorFullName;

    @Schema(description = "Mentor email address", example = "aarav.sharma@example.com")
    private String mentorEmail;

    @Schema(description = "Commission percentage applied to mentor (custom rate if configured, otherwise platform default)", example = "8.0")
    private Double commissionPercentage;
}
