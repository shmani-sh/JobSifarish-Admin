package com.jobSifarish.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RejectPayoutAccountRequestDTO {

    @NotBlank(message = "Rejection reason is required")
    @Size(max = 300, message = "Rejection reason cannot exceed 300 characters")
    private String reason;
}
