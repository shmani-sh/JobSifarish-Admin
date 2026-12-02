package com.jobSifarish.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaiveDuesRequestDTO {

    @DecimalMin(value = "0.01", message = "Waiver amount must be positive")
    private Double amount; // Null = waive full outstanding dues

    @NotBlank(message = "Remarks are required when waiving mentor dues")
    @Size(max = 500, message = "Remarks cannot exceed 500 characters")
    private String remarks;
}
