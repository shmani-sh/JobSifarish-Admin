package com.jobSifarish.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload to update or reset a mentor's custom platform commission percentage")
public class UpdateMentorCommissionRequestDTO {

    @DecimalMin(value = "0.0", message = "Commission percentage must be at least 0.0%")
    @DecimalMax(value = "100.0", message = "Commission percentage cannot exceed 100.0%")
    @Schema(description = "Custom platform commission percentage (0.0% to 100.0%). Pass null or omit to reset to global platform default.", example = "7.5")
    private Double commissionPercentage;
}
