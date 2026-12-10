package com.jobSifarish.testimonial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Approve or reject a pending edit request. Remarks are shown to the author and are required on rejection. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TestimonialEditDecisionRequest {

    @NotNull(message = "approve is required")
    private Boolean approve;

    @Size(max = 300, message = "Remarks can be at most 300 characters")
    private String remarks;
}
