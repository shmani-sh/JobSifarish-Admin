package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Platform escrow, gateway fee, cancellation & anti-abuse settings synced with JobSifarish")
public class PlatformSettingsDTO {

    @DecimalMin(value = "0.0", message = "commissionPercentage must be >= 0")
    @DecimalMax(value = "50.0", message = "commissionPercentage must be <= 50")
    private Double commissionPercentage;

    @DecimalMin(value = "0.0", message = "gatewayFeePercentage must be >= 0")
    @DecimalMax(value = "25.0", message = "gatewayFeePercentage must be <= 25")
    private Double gatewayFeePercentage;

    @Min(value = 1, message = "escrowHoldHours must be >= 1")
    @Max(value = 720, message = "escrowHoldHours must be <= 720")
    private Integer escrowHoldHours;

    @Min(value = 0, message = "cancelGraceMinutes must be >= 0")
    @Max(value = 120, message = "cancelGraceMinutes must be <= 120")
    private Integer cancelGraceMinutes;

    @Min(value = 0, message = "maxReschedules must be >= 0")
    @Max(value = 10, message = "maxReschedules must be <= 10")
    private Integer maxReschedules;

    @Min(value = 1, message = "maxActiveUnpaidSessions must be >= 1")
    @Max(value = 20, message = "maxActiveUnpaidSessions must be <= 20")
    private Integer maxActiveUnpaidSessions;

    @Min(value = 1, message = "maxStrikes30Days must be >= 1")
    @Max(value = 20, message = "maxStrikes30Days must be <= 20")
    private Integer maxStrikes30Days;

    private Long updatedAt;
    private String updatedBy;
}
