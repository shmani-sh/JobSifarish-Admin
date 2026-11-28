package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Financial metric breakdown containing monetary amount and transaction count")
public class PaymentMetricDTO {

    @Schema(description = "Monetary amount for this category in INR", example = "5000.0")
    private Double amount;

    @Schema(description = "Number of transactions or sessions in this category", example = "10")
    private Integer count;

    @Schema(description = "Explanatory description of this payment stage", example = "Funds received from learner into platform account and secured in escrow")
    private String description;
}
