package com.jobSifarish.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayoutBatchResultDTO {
    private int totalProcessed;
    private double totalDisbursedAmount;
    private List<Long> processedPaymentIds;
    private String executionTime;
    private String message;
}
