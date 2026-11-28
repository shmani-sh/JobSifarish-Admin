package com.jobSifarish.user.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WithdrawReportRequest {

    @Size(max = 500, message = "Withdrawn reason cannot exceed 500 characters")
    private String withdrawnReason;
}
