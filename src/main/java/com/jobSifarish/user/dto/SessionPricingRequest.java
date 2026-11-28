package com.jobSifarish.user.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionPricingRequest {

    @DecimalMin(value = "0.0", message = "Session rate per minute cannot be negative")
    private Double sessionRatePerMinute;

    @DecimalMin(value = "0.0", message = "Session discount percentage cannot be negative")
    @DecimalMax(value = "100.0", message = "Session discount percentage cannot exceed 100")
    private Double sessionDiscountPercentage;
}
