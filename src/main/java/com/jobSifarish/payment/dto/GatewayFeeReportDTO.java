package com.jobSifarish.payment.dto;

import com.jobSifarish.payment.Money;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Reconciliation of gateway fee collected from learners vs. what the gateway really kept.
 * {@code netDifference} is positive when the platform collected more than it paid (only payments with fee data).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayFeeReportDTO {

    private Long from;
    private Long to;
    private int payments;
    private int paymentsWithFeeData;
    private double collectedFromLearners;
    private double actualGatewayFees;
    private double actualGatewayTax;
    private double netDifference;
    private int paymentsWhereFeeExceededCharge;
    private List<MethodLine> byMethod;
    private List<Shortfall> largestShortfalls;

    @Data
    @NoArgsConstructor
    public static class MethodLine {
        private String method;
        private int payments;
        private double amountPaid;
        private double collectedFromLearners;
        private double actualGatewayFees;
        /** Real fee as a percentage of the amount paid; compare with app.payment.gateway-fee-percentage. */
        private double actualFeePercent;
        private double difference;

        public MethodLine(String method) {
            this.method = method;
        }

        public void add(double amount, double collected, double fee) {
            payments++;
            amountPaid += amount;
            collectedFromLearners += collected;
            actualGatewayFees += fee;
        }

        public MethodLine rounded() {
            amountPaid = Money.round(amountPaid);
            collectedFromLearners = Money.round(collectedFromLearners);
            actualGatewayFees = Money.round(actualGatewayFees);
            difference = Money.round(collectedFromLearners - actualGatewayFees);
            actualFeePercent = amountPaid > 0 ? Money.round(actualGatewayFees * 100.0 / amountPaid) : 0.0;
            return this;
        }
    }

    public record Shortfall(Long paymentId, String method, double amountPaid, double collectedFromLearner,
                            double actualGatewayFee, double shortfall) {
    }
}
