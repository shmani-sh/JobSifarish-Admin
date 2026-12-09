package com.jobSifarish.service.impl;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dto.ReportDecisionRequestDTO;
import com.jobSifarish.dto.ReportDetailDTO;
import com.jobSifarish.dto.ReportSummaryDTO;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.service.AccountModerationService;
import com.jobSifarish.service.ReportModerationService;
import com.jobSifarish.specification.UserReportSpecifications;
import com.jobSifarish.specification.criteria.UserReportCriteria;
import com.jobSifarish.user.dao.ReportDiscussionDAO;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserRatingDAO;
import com.jobSifarish.user.dto.DiscussionMessageDTO;
import com.jobSifarish.user.entity.ReportDiscussionDO;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserRatingDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Moderation of user-vs-user reports. A decision is validated before anything is changed, only ACTIVE
 * reports can be decided, the deciding admin is recorded, and both parties are informed.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportModerationServiceImpl implements ReportModerationService {

    private final ReportUserDAO reportUserDAO;
    private final ReportDiscussionDAO reportDiscussionDAO;
    private final UserRatingDAO userRatingDAO;
    private final AccountModerationService accountModerationService;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;
    private final NotificationEventPublisher notifications;

    private static final java.util.Set<String> ALLOWED_STATUSES = java.util.Set.of(
            "ACTIVE", "OPEN", "UNDER_REVIEW", "RESOLVED", "WITHDRAWN", "DISMISSED");

    @Override
    @Transactional(readOnly = true)
    public Page<ReportSummaryDTO> getReports(String query, String status, String reportType, int pageNo, int noOfRecords) {
        String normalizedStatus = parseStatusFilter(status);
        UserReportCriteria criteria = new UserReportCriteria(query, normalizedStatus, reportType);
        return reportUserDAO.findAll(UserReportSpecifications.matching(criteria),
                        Paging.of(pageNo, noOfRecords, 10, Sort.by(Sort.Direction.DESC, "reportTime")))
                .map(this::toSummary);
    }

    private static String parseStatusFilter(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        String upper = status.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(upper)) {
            throw BusinessException.badRequest(
                    "Invalid report status '" + status + "'. Allowed: ALL, ACTIVE, OPEN, UNDER_REVIEW, RESOLVED, WITHDRAWN, DISMISSED");
        }
        return upper;
    }

    @Override
    @Transactional(readOnly = true)
    public ReportDetailDTO getReportDetail(String reportId) {
        return toDetail(load(reportId));
    }

    @Override
    @Transactional
    public ReportDetailDTO decideReport(String reportId, ReportDecisionRequestDTO request) {
        // 1. validate everything BEFORE touching the entity
        ReportDecision decision = ReportDecision.parse(request.getDecision());
        String remarks = request.getAdminRemarks().trim();
        ReportUserDO report = load(reportId);
        if (report.getStatus() == null || !UserReportSpecifications.OPEN_STATUSES.contains(report.getStatus().toUpperCase(Locale.ROOT))) {
            throw BusinessException.conflict("Only ACTIVE reports can be decided (current status: " + report.getStatus() + ")");
        }
        UserDO reported = report.getReportedToUserDO();
        if ((decision == ReportDecision.WARN_USER || decision == ReportDecision.SUSPEND_USER) && reported == null) {
            throw BusinessException.conflict("The reported account no longer exists");
        }
        AdminUserModel admin = currentAdmin.get();

        // 2. side effects of the decision (suspension does its own permission checks and audit)
        if (decision == ReportDecision.SUSPEND_USER) {
            accountModerationService.block(reported, "Report #" + report.getReportUserId() + ": " + remarks, "USER_SUSPENDED_FROM_REPORT");
        } else if (decision == ReportDecision.WARN_USER) {
            notifications.publish(null, reported, NotificationType.SYSTEM_ALERT, report.getReportUserId(),
                    "Warning from the JobSifarish team about your recent activity: " + remarks
                            + " Repeated violations can lead to suspension.");
        }

        // 3. close the report
        String previousStatus = report.getStatus();
        report.setStatus(decision.resultingStatus);
        report.setResolutionAction(decision.resolutionAction);
        report.setResolutionRemarks(remarks);
        report.setResolvedTime(System.currentTimeMillis());
        report.setResolvedBy(admin.getEmailAddress());
        reportUserDAO.save(report);

        audit.record("USER_REPORT_" + decision.name(), AuditTarget.USER_REPORT, report.getReportUserId(),
                AdminAuditService.snapshot("status", previousStatus),
                AdminAuditService.snapshot("status", report.getStatus(), "resolutionAction", decision.resolutionAction),
                remarks);

        if (report.getReportedByUserDO() != null) {
            notifications.publish(null, report.getReportedByUserDO(), NotificationType.SYSTEM_ALERT, report.getReportUserId(),
                    "Your report has been reviewed by the JobSifarish team. Outcome: " + decision.resolutionAction.toLowerCase(Locale.ROOT) + ".");
        }
        return toDetail(report);
    }

    private ReportUserDO load(String reportId) {
        Long id = HashIdUtil.decodeOrParse(reportId == null ? null : reportId.trim());
        if (id == null) {
            throw BusinessException.badRequest("Invalid report identifier: " + reportId);
        }
        return reportUserDAO.findById(id).orElseThrow(() -> BusinessException.notFound("Report not found: " + reportId));
    }

    private ReportSummaryDTO toSummary(ReportUserDO r) {
        UserDO by = r.getReportedByUserDO();
        UserDO to = r.getReportedToUserDO();
        return ReportSummaryDTO.builder()
                .reportId(HashIdUtil.encode(r.getReportUserId()))
                .reporterUserId(by != null ? HashIdUtil.encode(by.getUserId()) : "")
                .reporterName(by != null ? by.getFullName() : "Anonymous")
                .reporterEmail(by != null ? by.getEmailAddress() : "")
                .reportedUserId(to != null ? HashIdUtil.encode(to.getUserId()) : "")
                .reportedUserName(to != null ? to.getFullName() : "Unknown")
                .reportedUserEmail(to != null ? to.getEmailAddress() : "")
                .liveSessionId(r.getLiveSessionId())
                .reportType(r.getReportType())
                .reportComment(r.getReportComment())
                .reportTime(r.getReportTime())
                .status(r.getStatus())
                .resolutionAction(r.getResolutionAction())
                .resolvedTime(r.getResolvedTime())
                .build();
    }

    private ReportDetailDTO toDetail(ReportUserDO r) {
        ReportSummaryDTO s = toSummary(r);
        UserDO reported = r.getReportedToUserDO();
        long totalReports = 0;
        Double averageRating = null;
        String userStatus = "UNKNOWN";
        if (reported != null) {
            totalReports = reportUserDAO.countByReportedToUserDO(reported);
            userStatus = reported.isUserBlocked() ? "BLOCKED" : (reported.isDeleted() ? "DELETED" : "ACTIVE");
            List<UserRatingDO> ratings = userRatingDAO.getRemarkListForUser(reported);
            if (ratings != null && !ratings.isEmpty()) {
                averageRating = ratings.stream().mapToDouble(UserRatingDO::getRatingValue).average().orElse(0.0);
            }
        }

        List<DiscussionMessageDTO> messages = new ArrayList<>();
        List<ReportDiscussionDO> discussions = reportDiscussionDAO.findByReportUserDOOrderBySentTimeAsc(r);
        if (discussions != null) {
            for (ReportDiscussionDO d : discussions) {
                messages.add(DiscussionMessageDTO.builder()
                        .discussionId(d.getDiscussionId() != null ? String.valueOf(d.getDiscussionId()) : "")
                        .senderUserId(d.getSenderUserDO() != null ? HashIdUtil.encode(d.getSenderUserDO().getUserId()) : "")
                        .senderName(d.getSenderUserDO() != null ? d.getSenderUserDO().getFullName() : "Participant")
                        .message(d.getMessage())
                        .sentTime(d.getSentTime())
                        .build());
            }
        }

        return ReportDetailDTO.builder()
                .reportId(s.getReportId())
                .reporterUserId(s.getReporterUserId())
                .reporterName(s.getReporterName())
                .reporterEmail(s.getReporterEmail())
                .reportedUserId(s.getReportedUserId())
                .reportedUserName(s.getReportedUserName())
                .reportedUserEmail(s.getReportedUserEmail())
                .reportedUserTotalReportsReceived((int) totalReports)
                .reportedUserRating(averageRating)
                .reportedUserStatus(userStatus)
                .liveSessionId(r.getLiveSessionId())
                .reportType(r.getReportType())
                .reportComment(r.getReportComment())
                .reportTime(r.getReportTime())
                .status(r.getStatus())
                .withdrawnTime(r.getWithdrawnTime() != null ? String.valueOf(r.getWithdrawnTime()) : null)
                .withdrawnBy(r.getWithdrawnBy())
                .withdrawnByName(r.getWithdrawnByName())
                .withdrawnReason(r.getWithdrawnReason())
                .resolutionAction(r.getResolutionAction())
                .resolutionRemarks(r.getResolutionRemarks())
                .resolvedBy(r.getResolvedBy())
                .resolvedTime(r.getResolvedTime())
                .discussionMessages(messages)
                .build();
    }
}
