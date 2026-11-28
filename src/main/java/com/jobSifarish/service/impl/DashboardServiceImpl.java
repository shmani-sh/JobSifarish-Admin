package com.jobSifarish.service.impl;

import com.jobSifarish.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.dto.PlatformMetricsDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.payment.dao.PaymentDAO;
import com.jobSifarish.payment.dto.AdminPaymentOverviewDTO;
import com.jobSifarish.service.AdminPaymentServices;
import com.jobSifarish.service.DashboardService;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserDAO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardServiceImpl implements DashboardService {

    private final UserDAO userDAO;
    private final RequestedUserForLiveSessionApprovalDAO approvalDAO;
    private final JobDAO jobDAO;
    private final ApplyJobDAO applyJobDAO;
    private final LiveSessionDAO liveSessionDAO;
    private final ReportUserDAO reportUserDAO;
    private final PaymentDAO paymentDAO;
    private final AdminPaymentServices paymentServices;

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PlatformMetricsDTO>> getPlatformMetrics() {
        try {
            long totalUsers = userDAO.count();
            long blockedUsers = 0;
            long verifiedMentors = 0;
            try {
                verifiedMentors = userDAO.countByMentorVerifiedTrue();
            } catch (Exception ignored) {
            }

            long pendingMentorApprovals = 0;
            try {
                pendingMentorApprovals = approvalDAO.countByStatus("PENDING");
            } catch (Exception ignored) {
            }

            long totalJobs = jobDAO.count();
            long activeJobs = 0;
            try {
                activeJobs = jobDAO.countByStatus(JobStatus.ACTIVE);
            } catch (Exception ignored) {
            }

            long totalApplications = applyJobDAO.count();

            long totalSessions = liveSessionDAO.count();
            long completedSessions = 0;
            long cancelledSessions = 0;
            try {
                completedSessions = liveSessionDAO.countByStatus(SessionStatus.COMPLETED);
                cancelledSessions = liveSessionDAO.countByStatus(SessionStatus.CANCELLED);
            } catch (Exception ignored) {
            }

            long pendingReports = 0;
            long resolvedReports = 0;
            try {
                pendingReports = reportUserDAO.countByStatus("ACTIVE");
                resolvedReports = reportUserDAO.countByStatus("RESOLVED");
            } catch (Exception ignored) {
            }

            double grossVolume = 0.0;
            double inEscrow = 0.0;
            double disbursed = 0.0;
            double revenue = 0.0;
            try {
                ResponseEntity<ApiResponse<AdminPaymentOverviewDTO>> overviewResp = paymentServices.getPaymentOverview();
                if (overviewResp != null && overviewResp.getBody() != null && overviewResp.getBody().getData() != null) {
                    AdminPaymentOverviewDTO ov = overviewResp.getBody().getData();
                    if (ov.getPaymentReceived() != null) inEscrow = ov.getPaymentReceived().getAmount();
                    if (ov.getPaymentCompleted() != null) disbursed = ov.getPaymentCompleted().getAmount();
                    grossVolume = inEscrow + disbursed;
                }
            } catch (Exception ignored) {
            }

            PlatformMetricsDTO metrics = PlatformMetricsDTO.builder()
                    .totalUsers(totalUsers)
                    .activeUsers(totalUsers - blockedUsers)
                    .verifiedMentors(verifiedMentors)
                    .pendingMentorApprovals(pendingMentorApprovals)
                    .blockedUsers(blockedUsers)
                    .totalJobs(totalJobs)
                    .activeJobs(activeJobs)
                    .totalApplications(totalApplications)
                    .totalSessions(totalSessions)
                    .completedSessions(completedSessions)
                    .cancelledSessions(cancelledSessions)
                    .pendingReports(pendingReports)
                    .resolvedReports(resolvedReports)
                    .grossTransactionVolume(grossVolume)
                    .fundsInEscrow(inEscrow)
                    .totalDisbursedPayouts(disbursed)
                    .platformRevenue(revenue)
                    .build();

            return ResponseEntity.ok(ApiResponse.success(200, "Platform metrics retrieved successfully", metrics));
        } catch (Exception e) {
            log.error("Error retrieving platform metrics: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error computing platform metrics: " + e.getMessage()));
        }
    }
}