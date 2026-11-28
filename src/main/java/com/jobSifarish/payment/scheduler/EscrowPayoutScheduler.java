package com.jobSifarish.payment.scheduler;

import com.jobSifarish.admin.service.AdminPaymentServices;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.PayoutBatchResultDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Automated 3-day Escrow Payout Scheduler.
 * Runs periodically (default: every 15 minutes) to disburse mentor payouts
 * for live sessions that completed >= 3 days ago without any learner dispute.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.payment.escrow-scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class EscrowPayoutScheduler {

    private final AdminPaymentServices adminPaymentServices;

    /**
     * Executes every 15 minutes to process all matured escrow payments.
     */
    @Scheduled(cron = "${app.payment.escrow-payout.cron:0 0/15 * * * ?}")
    public void scheduleEscrowDisbursement() {
        try {
            log.info("Starting automated 3-day escrow payout scan...");
            ApiResponse<PayoutBatchResultDTO> response = adminPaymentServices.processEligiblePayouts().getBody();
            if (response != null && response.getData() != null) {
                PayoutBatchResultDTO batch = response.getData();
                if (batch.getTotalProcessed() > 0) {
                    log.info("Escrow payout batch executed: {} payments disbursed, total: ₹{}",
                            batch.getTotalProcessed(), batch.getTotalDisbursedAmount());
                } else {
                    log.debug("Escrow payout scan completed: 0 mature payments ready for disbursement.");
                }
            }
        } catch (Exception e) {
            log.error("Error during scheduled escrow payout execution: {}", e.getMessage(), e);
        }
    }
}
