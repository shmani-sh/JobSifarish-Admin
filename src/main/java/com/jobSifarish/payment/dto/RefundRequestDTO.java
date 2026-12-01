package com.jobSifarish.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundRequestDTO {

    @NotBlank(message = "reason is required for every refund (kept in the audit log)")
    @Size(max = 1000, message = "reason cannot exceed 1000 characters")
    private String reason;
}
