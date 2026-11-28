package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Mentor financial earnings summary with net payout, escrow tracking, and full payment details")
public class MentorEarningsSummaryDTO {

    @Schema(description = "Net earnings disbursed to mentor account (after commission deduction)", example = "4500.0")
    private Double completedAmount;

    @Schema(description = "Alias for completedAmount (received amount disbursed to mentor)", example = "4500.0")
    private Double receivedAmount;

    @Schema(description = "Net earnings currently processing (in 3-day holding window after session completion)", example = "900.0")
    private Double inProcessAmount;

    @Schema(description = "Gross funds held in escrow for upcoming confirmed sessions", example = "1000.0")
    private Double pendingAmount;

    @Schema(description = "Total net earnings (completed + in-process)", example = "5400.0")
    private Double totalEarnings;

    @Schema(description = "Total platform commission deducted across all sessions", example = "600.0")
    private Double totalCommissionDeducted;

    @Schema(description = "Total gross volume paid by learners", example = "6000.0")
    private Double totalGrossAmount;

    @Schema(description = "Currency", example = "INR")
    private String currency;

    @Schema(description = "Number of successfully disbursed sessions", example = "5")
    private int completedCount;

    @Schema(description = "Alias for completedCount", example = "5")
    private Integer completedSession;

    @Schema(description = "Number of completed sessions currently processing in 3-day window", example = "1")
    private int inProcessCount;

    @Schema(description = "Number of upcoming confirmed sessions awaiting completion", example = "1")
    private int pendingCount;

    @Schema(description = "Alias for pendingCount", example = "1")
    private Integer pendingSession;

    @Schema(description = "Total sessions booked with this mentor", example = "7")
    private int totalSessions;

    @Schema(description = "Alias for totalSessions", example = "7")
    private Integer totalSession;

    @Schema(description = "All payment transactions and escrow status details for this mentor")
    @Builder.Default
    private List<MentorPaymentItemDTO> paymentDetails = Collections.emptyList();
}
