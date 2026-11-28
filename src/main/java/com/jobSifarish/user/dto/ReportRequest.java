package com.jobSifarish.user.dto;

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
public class ReportRequest {

    @NotBlank(message = "Report type is required")
    @Size(max = 50, message = "Report type cannot exceed 50 characters")
    private String type; // e.g. "HARASSMENT", "SPAM", "FAKE_PROFILE", "INAPPROPRIATE_CONTENT"

    @Size(max = 1000, message = "Comment cannot exceed 1000 characters")
    private String comment;
}
