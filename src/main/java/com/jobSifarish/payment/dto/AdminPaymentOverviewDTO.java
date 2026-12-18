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

    @Schema(description = "Payments frozen because the learner raised a dispute")
    private PaymentMetricDTO paymentDisputed;

    @Schema(description = "Refunds requested at the gateway and not yet confirmed")
    private PaymentMetricDTO refundPending;

    @Schema(description = "Refunds confirmed by the gateway")
    private PaymentMetricDTO refunded;

    @Schema(description = "Refunds the gateway rejected; need admin attention")
    private PaymentMetricDTO refundFailed;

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
    @Schema(description = "All captured learner payments that were not refunded")
    private Double totalGrossVolume;
    @Schema(description = "Commission realised on payouts already disbursed")
    private Double totalPlatformCommissionEarned;
    @Schema(description = "Commission expected on money still held (escrow / hold / dispute)")
    private Double totalPlatformCommissionPending;
    private Double totalNetDisbursed;

    @Schema(description = "Non-refundable learner gateway charges collected across captured transactions")
    private Double totalGatewayChargesCollected;

    @Schema(description = "Total outstanding penalty & gateway dues owed by mentors")
    private Double totalMentorPendingDues;

    @Schema(description = "Count of mentors with non-zero pending dues")
    private Long mentorsWithPendingDuesCount;

    private String currency;

    @Schema(description = "Only when period/from/to is given: money that moved in that period (received, refunded, "
            + "paid to mentors, commission...). The figures above stay all-time / right now.")
    private com.jobSifarish.payment.report.dto.PaymentSummaryReportDTO periodSummary;
}
