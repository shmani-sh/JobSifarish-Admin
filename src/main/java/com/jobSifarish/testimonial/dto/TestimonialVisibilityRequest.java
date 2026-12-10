package com.jobSifarish.testimonial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Hide (visible=false, reason required: the author sees it) or show again (visible=true). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TestimonialVisibilityRequest {

    @NotNull(message = "visible is required")
    private Boolean visible;

    @Size(max = 300, message = "Reason can be at most 300 characters")
    private String reason;
}
