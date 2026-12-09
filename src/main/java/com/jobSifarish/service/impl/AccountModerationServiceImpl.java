package com.jobSifarish.service.impl;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.StaffGuard;
import com.jobSifarish.service.AccountModerationService;
import com.jobSifarish.service.SessionAdminService;
import com.jobSifarish.user.dao.RefreshTokenDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single implementation of "take an account out of the platform" used by the user directory (block / soft delete)
 * and by report moderation (SUSPEND_USER), so every path does the same things:
 * permission checks, block/delete flags, refresh-token revocation (logs the user out everywhere),
 * cancellation + refund of upcoming sessions, audit, and a notification to the user.
 */
@Service
@RequiredArgsConstructor
public class AccountModerationServiceImpl implements AccountModerationService {

    private final UserDAO userDAO;
    private final RefreshTokenDAO refreshTokenDAO;
    private final SessionAdminService sessionAdminService;
    private final StaffGuard staffGuard;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;
    private final NotificationEventPublisher notifications;

    @Override
    @Transactional
    public SessionAdminService.CancellationSummary block(UserDO target, String reason, String auditAction) {
        AdminUserModel actor = currentAdmin.get();
        staffGuard.assertCanModerate(actor, target);
        staffGuard.assertNotLastActiveAdmin(target);

        boolean wasBlocked = target.isUserBlocked();
        target.setUserBlocked(true);
        userDAO.save(target);
        refreshTokenDAO.deleteByUser(target);
        SessionAdminService.CancellationSummary summary =
                sessionAdminService.cancelUpcomingSessions(target, false, "Account suspended: " + reason);

        audit.record(auditAction, AuditTarget.USER, target.getUserId(),
                AdminAuditService.snapshot("blocked", wasBlocked),
                AdminAuditService.snapshot("blocked", true, "cancelledSessions", summary.cancelledSessions(),
                        "refundsIssued", summary.refundsIssued(), "refundIssues", summary.refundIssues()),
                reason);
        notifications.publish(null, target, NotificationType.SYSTEM_ALERT, target.getUserId(),
                "Your JobSifarish account has been suspended. Reason: " + reason + " Contact support if you believe this is a mistake.");
        return summary;
    }

    @Override
    @Transactional
    public void unblock(UserDO target, String reason) {
        AdminUserModel actor = currentAdmin.get();
        staffGuard.assertCanModerate(actor, target);
        boolean wasBlocked = target.isUserBlocked();
        target.setUserBlocked(false);
        userDAO.save(target);
        audit.record("USER_UNBLOCKED", AuditTarget.USER, target.getUserId(),
                AdminAuditService.snapshot("blocked", wasBlocked), AdminAuditService.snapshot("blocked", false), reason);
        notifications.publish(null, target, NotificationType.SYSTEM_ALERT, target.getUserId(),
                "Your JobSifarish account has been reactivated.");
    }

    @Override
    @Transactional
    public SessionAdminService.CancellationSummary softDelete(UserDO target, String reason) {
        AdminUserModel actor = currentAdmin.get();
        staffGuard.assertCanModerate(actor, target);
        staffGuard.assertNotLastActiveAdmin(target);

        boolean wasDeleted = target.isDeleted();
        target.setDeleted(true);
        target.setDeletedAt(System.currentTimeMillis());
        target.setAvailableForSession(false);
        userDAO.save(target);
        refreshTokenDAO.deleteByUser(target);
        SessionAdminService.CancellationSummary summary =
                sessionAdminService.cancelUpcomingSessions(target, false, "Account deactivated: " + reason);

        audit.record("USER_SOFT_DELETED", AuditTarget.USER, target.getUserId(),
                AdminAuditService.snapshot("deleted", wasDeleted),
                AdminAuditService.snapshot("deleted", true, "cancelledSessions", summary.cancelledSessions(),
                        "refundIssues", summary.refundIssues()),
                reason);
        return summary;
    }

    @Override
    @Transactional
    public void restore(UserDO target, String reason) {
        AdminUserModel actor = currentAdmin.get();
        staffGuard.assertCanModerate(actor, target);
        boolean wasDeleted = target.isDeleted();
        target.setDeleted(false);
        target.setDeletedAt(null);
        userDAO.save(target);
        audit.record("USER_RESTORED", AuditTarget.USER, target.getUserId(),
                AdminAuditService.snapshot("deleted", wasDeleted), AdminAuditService.snapshot("deleted", false), reason);
    }
}
