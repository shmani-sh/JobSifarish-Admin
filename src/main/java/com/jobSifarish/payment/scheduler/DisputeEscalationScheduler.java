package com.jobSifarish.payment.scheduler;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.payment.dao.PaymentAuditLogDAO;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.entity.PaymentAuditLogDO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.service.AdminEmailAlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Escalates payment disputes that remain open longer than {@code app.dispute.escalate-after-days}
 * once per dispute: logs an alert, records a {@code DISPUTE_ESCALATED} audit entry, and emails every
 * active {@code ADMIN} in {@code public.admin_user_model}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.scheduler.dispute-escalation.enabled", havingValue = "true", matchIfMissing = true)
public class DisputeEscalationScheduler {

    private final PaymentDAO paymentDAO;

    @Autowired(required = false)
    private PaymentAuditLogDAO paymentAuditLogDAO;

    @Autowired(required = false)
    private AdminUserDAO adminUserDAO;

    @Autowired(required = false)
    private AdminEmailAlertService emailAlertService;

    @Value("${app.dispute.escalate-after-days:5}")
    private long disputeEscalateAfterDays = 5;

    @Scheduled(fixedDelayString = "${app.scheduler.dispute-escalation-ms:3600000}")
    @Transactional
    public void escalateStaleDisputes() {
        escalateStaleDisputes(System.currentTimeMillis());
    }

    public void escalateStaleDisputes(long now) {
        long cutoff = now - disputeEscalateAfterDays * 86_400_000L;
        List<AdminUserModel> admins = null;
        for (PaymentDO payment : paymentDAO.findByDisputeStatus("RAISED")) {
            if (payment.getDisputeRaisedAt() == null) {
                payment.setDisputeRaisedAt(now);
                paymentDAO.save(payment);
                continue;
            }
            if (payment.getDisputeEscalatedAt() != null || payment.getDisputeRaisedAt() > cutoff) {
                continue;
            }
            payment.setDisputeEscalatedAt(now);
            paymentDAO.save(payment);
            recordEscalationAudit(payment, now);
            log.error("ALERT: dispute on paymentId={} has been open for more than {} days; resolve it at /api/admin/payment/disputes",
                    payment.getPaymentId(), disputeEscalateAfterDays);

            if (emailAlertService != null && adminUserDAO != null) {
                if (admins == null) {
                    admins = adminUserDAO.findByRoleAndIsActiveTrueAndIsUserBlockedFalseAndIsDeletedFalse(AdminRole.ADMIN);
                }
                long openDays = Math.max(disputeEscalateAfterDays, (now - payment.getDisputeRaisedAt()) / 86_400_000L);
                for (AdminUserModel admin : admins) {
                    if (admin.getEmailAddress() == null || admin.getEmailAddress().isBlank()) {
                        continue;
                    }
                    try {
                        emailAlertService.sendDisputeEscalationAlertEmail(
                                admin.getEmailAddress(), admin.getFullName(), payment.getPaymentId(), openDays);
                    } catch (Exception e) {
                        log.warn("Dispute escalation alert e-mail failed for adminId={}: {}", admin.getAdminId(), e.getMessage());
                    }
                }
            }
        }
    }

    private void recordEscalationAudit(PaymentDO payment, long now) {
        if (paymentAuditLogDAO == null) {
            return;
        }
        try {
            paymentAuditLogDAO.save(PaymentAuditLogDO.builder()
                    .paymentId(payment.getPaymentId())
                    .orderId(payment.getOrderId())
                    .actorRole("SCHEDULER")
                    .eventType("DISPUTE_ESCALATED")
                    .previousStatus("RAISED")
                    .newStatus("RAISED")
                    .amount(payment.getNetPayoutAmount())
                    .details("Dispute open for more than " + disputeEscalateAfterDays + " days")
                    .createdAt(now)
                    .build());
        } catch (Exception e) {
            log.warn("Dispute escalation audit log failed for paymentId={}: {}", payment.getPaymentId(), e.getMessage());
        }
    }
}
