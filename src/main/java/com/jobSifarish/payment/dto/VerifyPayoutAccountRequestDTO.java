package com.jobSifarish.payment.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VerifyPayoutAccountRequestDTO {

    @Size(max = 500, message = "Admin notes cannot exceed 500 characters")
    private String adminNotes;
}
