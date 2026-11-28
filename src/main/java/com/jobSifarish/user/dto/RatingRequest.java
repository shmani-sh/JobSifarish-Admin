package com.jobSifarish.user.dto;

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
public class RatingRequest {

    @NotNull(message = "Rating value is required")
    @DecimalMin(value = "1.0", message = "Minimum rating value is 1.0")
    @DecimalMax(value = "5.0", message = "Maximum rating value is 5.0")
    private Double ratingValue;

    @Size(max = 1000, message = "Remark cannot exceed 1000 characters")
    private String userRemark;
}
