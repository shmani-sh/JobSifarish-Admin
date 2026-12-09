package com.jobSifarish.service.impl;

import com.jobSifarish.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.dto.DisputeCountsDTO;
import com.jobSifarish.dto.PlatformMetricsDTO;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.payment.dto.AdminPaymentOverviewDTO;
import com.jobSifarish.payment.service.PaymentAdminService;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.service.DashboardService;
import com.jobSifarish.service.DisputeQueueService;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.dao.UserDAO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Platform KPIs computed with COUNT/SUM queries. Financial figures come from the same aggregates as the
 * payments overview, so the dashboard and the payments screen always agree. Non-financial staff roles get no money figures.
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final UserDAO userDAO;
    private final RequestedUserForLiveSessionApprovalDAO approvalDAO;
    private final JobDAO jobDAO;
    private final ApplyJobDAO applyJobDAO;
    private final LiveSessionDAO liveSessionDAO;
    private final DisputeQueueService disputeQueueService;
    private final PaymentAdminService paymentAdminService;
    private final CurrentAdmin currentAdmin;

    @Override
    @Transactional(readOnly = true)
    public PlatformMetricsDTO getPlatformMetrics() {
        long totalUsers = userDAO.count();
        long blocked = userDAO.countBlockedUsers();
        long deleted = userDAO.countDeletedUsers();
        DisputeCountsDTO openDisputes = disputeQueueService.openCounts();

        PlatformMetricsDTO.PlatformMetricsDTOBuilder metrics = PlatformMetricsDTO.builder()
                .totalUsers(totalUsers)
                .blockedUsers(blocked)
                .activeUsers(Math.max(0, totalUsers - blocked - deleted))
                .verifiedMentors(userDAO.countByMentorVerifiedTrue())
                .pendingMentorApprovals(approvalDAO.countByStatus("PENDING"))
                .totalJobs(jobDAO.count())
                .activeJobs(jobDAO.countByStatus(JobStatus.ACTIVE))
                .totalApplications(applyJobDAO.count())
                .totalSessions(liveSessionDAO.count())
                .completedSessions(liveSessionDAO.countByStatus(SessionStatus.COMPLETED))
                .cancelledSessions(liveSessionDAO.countByStatus(SessionStatus.CANCELLED))
                .pendingReports(openDisputes.getTotal())
                .openDisputes(openDisputes);

        if (currentAdmin.isAdmin() || currentAdmin.isFinance()) {
            AdminPaymentOverviewDTO money = paymentAdminService.overview();
            metrics.grossTransactionVolume(money.getTotalGrossVolume())
                    .fundsInEscrow(money.getPaymentReceivedAmount())
                    .totalDisbursedPayouts(money.getTotalNetDisbursed())
                    .platformRevenue(money.getTotalPlatformCommissionEarned())
                    .totalMentorPendingDues(money.getTotalMentorPendingDues())
                    .mentorsWithPendingDues(money.getMentorsWithPendingDuesCount());
        }
        return metrics.build();
    }
}
