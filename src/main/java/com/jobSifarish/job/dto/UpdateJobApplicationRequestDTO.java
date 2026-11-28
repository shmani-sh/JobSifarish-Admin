package com.jobSifarish.job.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request payload for candidate updating their active application or requesting a new resume upload URL")
public class UpdateJobApplicationRequestDTO {

    @Schema(description = "Updated cover note or pitch to referrer/recruiter", example = "Updated note with recent cloud certifications.")
    private String message;

    @Schema(description = "Original file name to generate pre-signed S3 uploadUrl for replacing resume", example = "rohan_verma_updated_cv.pdf")
    private String fileName;

    @Schema(description = "Optional existing S3 path or external resume URL reference")
    private String resumePath;
}
