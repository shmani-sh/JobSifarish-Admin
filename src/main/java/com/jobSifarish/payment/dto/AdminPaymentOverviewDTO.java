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
@Schema(description = "Admin payment overview tracking funds received, processed, completed, and pending")
public class AdminPaymentOverviewDTO {

    @Schema(description = "Payments received from learners into platform escrow account")
    private PaymentMetricDTO paymentReceived;

    @Schema(description = "Payments currently being processed for payout after session completion (within 3-day hold window)")
    private PaymentMetricDTO paymentProcessed;

    @Schema(description = "Payments successfully disbursed / completed to mentors")
    private PaymentMetricDTO paymentCompleted;

    @Schema(description = "Bookings or sessions with payment pending from learner")
    private PaymentMetricDTO paymentPending;

    // Flat fields for simple frontend access
    private Double paymentReceivedAmount;
    private Integer paymentReceivedCount;

    private Double paymentProcessedAmount;
    private Integer paymentProcessedCount;

    private Double paymentCompletedAmount;
    private Integer paymentCompletedCount;

    private Double paymentPendingAmount;
    private Integer paymentPendingCount;

    // Platform Financial Totals
    private Double totalGrossVolume;
    private Double totalPlatformCommissionEarned;
    private Double totalNetDisbursed;
    private String currency;
}
