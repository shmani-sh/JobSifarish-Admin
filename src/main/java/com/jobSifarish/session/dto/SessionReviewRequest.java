package com.jobSifarish.session.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionReviewRequest {

    @Schema(description = "Rating from 1.0 to 5.0 stars", example = "5.0", minimum = "1.0", maximum = "5.0")
    @NotNull(message = "Rating value is required")
    @DecimalMin(value = "1.0", message = "Minimum rating is 1.0")
    @DecimalMax(value = "5.0", message = "Maximum rating is 5.0")
    @JsonAlias({"rating", "stars"})
    private Double ratingValue;

    @Schema(description = "Feedback or review comments for the mentor", example = "Outstanding system design guidance and clear mock interview critique.")
    @Size(max = 1000, message = "Review comment cannot exceed 1000 characters")
    @JsonAlias({"comment", "feedback", "userRemark"})
    private String review;
}
