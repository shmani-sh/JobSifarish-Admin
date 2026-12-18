package com.jobSifarish.payment.scheduler;

import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.gateway.CashfreeAdminGateway;
import com.jobSifarish.payment.gateway.PaymentGateway;
// import com.jobSifarish.payment.gateway.PaytmAdminGateway;
import com.jobSifarish.payment.service.PaymentAdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Replaces the old auto-payout scheduler (which marked payouts as DISBURSED without moving money).
 * This job never pays anyone. It only asks the gateway (Cashfree) for the final state of refunds that were still
 * "pending" when issued, and records processed/failed. Each payment is handled in its own transaction
 * with a row lock, so running on several instances at once is safe.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.payment.refund-reconcile.enabled", havingValue = "true", matchIfMissing = true)
public class RefundReconciliationScheduler {

    private final PaymentDAO paymentDAO;
    private final PaymentAdminService paymentAdminService;
    // [Razorpay/Paytm disabled 18 Dec 2026: uncomment to restore]
    // private final PaymentGateway gateway;
    // @Autowired(required = false)
    // private PaytmAdminGateway paytmGateway;
    @Autowired(required = false)
    private CashfreeAdminGateway cashfreeGateway;

    @Scheduled(cron = "${app.payment.refund-reconcile.cron:0 */10 * * * ?}")
    public void reconcilePendingRefunds() {
        // Only Cashfree is enabled (Razorpay/Paytm disabled 18 Dec 2026).
        boolean anyConfigured = cashfreeGateway != null && cashfreeGateway.isConfigured();
        if (!anyConfigured) {
            return;
        }
        List<Long> pending = paymentDAO.findPendingRefundIds();
        for (Long paymentId : pending) {
            try {
                paymentAdminService.reconcileRefund(paymentId);
            } catch (Exception e) {
                log.warn("Refund reconciliation failed for payment {}: {}", paymentId, e.getMessage());
            }
        }
        if (!pending.isEmpty()) {
            log.info("Refund reconciliation checked {} pending refund(s)", pending.size());
        }
    }
}
