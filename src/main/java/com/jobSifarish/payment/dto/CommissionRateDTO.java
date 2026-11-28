package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Platform commission rate and configuration details")
public class CommissionRateDTO {

    @Schema(description = "Platform commission percentage deducted from mentor earnings (0.0% to 50.0%)", example = "10.0")
    @NotNull(message = "Commission percentage cannot be null")
    @DecimalMin(value = "0.0", message = "Commission percentage must be at least 0.0%")
    @DecimalMax(value = "50.0", message = "Commission percentage cannot exceed 50.0%")
    private Double commissionPercentage;

    @Schema(description = "Description or reason for current commission setting", example = "Standard platform commission on live mentorship bookings")
    private String description;

    @Schema(description = "Epoch timestamp when commission rate was last updated", example = "1730282400000")
    private Long updatedAt;

    @Schema(description = "Email of the admin user who last updated this rate", example = "admin@jobsifarish.com")
    private String updatedBy;
}
