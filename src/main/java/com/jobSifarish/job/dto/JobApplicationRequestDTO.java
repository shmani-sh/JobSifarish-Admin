package com.jobSifarish.job.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobApplicationRequestDTO {

    @NotBlank(message = "Cover note or message is required")
    private String message;

    private String resumePath; // S3 path or uploaded file reference

    private String fileName;
}
