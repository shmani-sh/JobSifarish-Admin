package com.jobSifarish.admin.service.impl;

import com.jobSifarish.admin.dto.AdminReportDecisionRequestDTO;
import com.jobSifarish.admin.dto.AdminReportDetailDTO;
import com.jobSifarish.admin.dto.AdminReportSummaryDTO;
import com.jobSifarish.admin.service.AdminReportService;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.user.dao.ReportDiscussionDAO;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dao.UserRatingDAO;
import com.jobSifarish.user.dto.DiscussionMessageDTO;
import com.jobSifarish.user.entity.ReportDiscussionDO;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserRatingDO;
import com.jobSifarish.util.HashIdUtil;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminReportServiceImpl implements AdminReportService {

    private final ReportUserDAO reportUserDAO;
    private final ReportDiscussionDAO reportDiscussionDAO;
    private final UserDAO userDAO;
    private final UserRatingDAO userRatingDAO;

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AdminReportSummaryDTO>>> getReports(
            String query, String status, String reportType, int pageNo, int noOfRecords) {

        int validPage = Math.max(1, pageNo);
        int validLimit = (noOfRecords <= 0 || noOfRecords > 100) ? 10 : noOfRecords;
        PageRequest pageRequest = PageRequest.of(validPage - 1, validLimit, Sort.by(Sort.Direction.DESC, "reportTime"));

        Specification<ReportUserDO> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status.trim())) {
                predicates.add(cb.equal(cb.upper(root.get("status")), status.trim().toUpperCase()));
            }

            if (reportType != null && !reportType.trim().isEmpty() && !"ALL".equalsIgnoreCase(reportType.trim())) {
                predicates.add(cb.equal(cb.upper(root.get("reportType")), reportType.trim().toUpperCase()));
            }

            if (query != null && !query.trim().isEmpty()) {
                String pattern = "%" + query.trim().toLowerCase() + "%";
                Predicate commentMatch = cb.like(cb.lower(root.get("reportComment")), pattern);
                Predicate typeMatch = cb.like(cb.lower(root.get("reportType")), pattern);
                Predicate reporterName = cb.like(cb.lower(root.get("reportedByUserDO").get("fullName")), pattern);
                Predicate reporterEmail = cb.like(cb.lower(root.get("reportedByUserDO").get("emailAddress")), pattern);
                Predicate reportedName = cb.like(cb.lower(root.get("reportedToUserDO").get("fullName")), pattern);
                Predicate reportedEmail = cb.like(cb.lower(root.get("reportedToUserDO").get("emailAddress")), pattern);
                predicates.add(cb.or(commentMatch, typeMatch, reporterName, reporterEmail, reportedName, reportedEmail));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ReportUserDO> reportPage = reportUserDAO.findAll(spec, pageRequest);

        List<AdminReportSummaryDTO> dtoList = reportPage.getContent().stream()
                .map(this::mapToSummaryDTO)
                .collect(Collectors.toList());

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(validPage)
                .noOfRecords(validLimit)
                .totalRecords(reportPage.getTotalElements())
                .totalPages(reportPage.getTotalPages())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "User reports retrieved successfully", dtoList, pageMeta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<AdminReportDetailDTO>> getReportDetail(String reportId) {
        Long numericReportId = parseReportId(reportId);
        if (numericReportId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid report identifier: " + reportId));
        }

        ReportUserDO report = reportUserDAO.findById(numericReportId).orElse(null);
        if (report == null) {
            return ResponseEntity.status(404).body(ApiResponse.error(404, "Report not found with identifier: " + reportId));
        }

        AdminReportDetailDTO detail = mapToDetailDTO(report);
        return ResponseEntity.ok(ApiResponse.success(200, "Report details retrieved successfully", detail));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AdminReportDetailDTO>> decideReport(
            String reportId, AdminReportDecisionRequestDTO request, HttpServletRequest httpRequest) {

        Long numericReportId = parseReportId(reportId);
        if (numericReportId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid report identifier: " + reportId));
        }

        ReportUserDO report = reportUserDAO.findById(numericReportId).orElse(null);
        if (report == null) {
            return ResponseEntity.status(404).body(ApiResponse.error(404, "Report not found with identifier: " + reportId));
        }

        String decision = request.getDecision().trim().toUpperCase();
        long now = System.currentTimeMillis();

        report.setResolutionAction(decision);
        report.setResolutionRemarks(request.getAdminRemarks());
        report.setResolvedTime(now);
        report.setResolvedBy("ADMIN");

        switch (decision) {
            case "DISMISS" -> {
                report.setStatus("DISMISSED");
                log.info("Admin dismissed report #{}", numericReportId);
            }
            case "RESOLVE" -> {
                report.setStatus("RESOLVED");
                log.info("Admin marked report #{} as resolved", numericReportId);
            }
            case "WARN_USER" -> {
                report.setStatus("RESOLVED");
                log.info("Admin issued warning to user {} on report #{}", report.getReportedToUserDO().getUserId(), numericReportId);
            }
            case "SUSPEND_USER" -> {
                report.setStatus("RESOLVED");
                UserDO reportedUser = report.getReportedToUserDO();
                if (reportedUser != null) {
                    reportedUser.setUserBlocked(true);
                    userDAO.save(reportedUser);
                    log.warn("Admin suspended user account {} due to report #{}", reportedUser.getUserId(), numericReportId);
                }
            }
            default -> {
                return ResponseEntity.badRequest().body(ApiResponse.error(400, "Unsupported decision: " + decision + ". Valid options: DISMISS, RESOLVE, WARN_USER, SUSPEND_USER"));
            }
        }

        reportUserDAO.save(report);

        AdminReportDetailDTO detail = mapToDetailDTO(report);
        return ResponseEntity.ok(ApiResponse.success(200, "Report decision executed successfully: " + decision, detail));
    }

    private AdminReportSummaryDTO mapToSummaryDTO(ReportUserDO r) {
        String maskedReportId = HashIdUtil.encode(r.getReportUserId());
        String reporterId = r.getReportedByUserDO() != null ? HashIdUtil.encode(r.getReportedByUserDO().getUserId()) : "";
        String reporterName = r.getReportedByUserDO() != null ? r.getReportedByUserDO().getFullName() : "Anonymous";
        String reporterEmail = r.getReportedByUserDO() != null ? r.getReportedByUserDO().getEmailAddress() : "";

        String reportedId = r.getReportedToUserDO() != null ? HashIdUtil.encode(r.getReportedToUserDO().getUserId()) : "";
        String reportedName = r.getReportedToUserDO() != null ? r.getReportedToUserDO().getFullName() : "Unknown";
        String reportedEmail = r.getReportedToUserDO() != null ? r.getReportedToUserDO().getEmailAddress() : "";

        return AdminReportSummaryDTO.builder()
                .reportId(maskedReportId)
                .reporterUserId(reporterId)
                .reporterName(reporterName)
                .reporterEmail(reporterEmail)
                .reportedUserId(reportedId)
                .reportedUserName(reportedName)
                .reportedUserEmail(reportedEmail)
                .reportType(r.getReportType())
                .reportComment(r.getReportComment())
                .reportTime(r.getReportTime())
                .status(r.getStatus())
                .resolutionAction(r.getResolutionAction())
                .resolvedTime(r.getResolvedTime())
                .build();
    }

    private AdminReportDetailDTO mapToDetailDTO(ReportUserDO r) {
        AdminReportSummaryDTO s = mapToSummaryDTO(r);

        UserDO reportedUser = r.getReportedToUserDO();
        int totalReportsReceived = 0;
        Double averageRating = null;
        String userStatus = "UNKNOWN";

        if (reportedUser != null) {
            List<ReportUserDO> allReports = reportUserDAO.getUserReportedList(reportedUser);
            totalReportsReceived = (allReports != null) ? allReports.size() : 0;
            userStatus = reportedUser.isUserBlocked() ? "BLOCKED" : (reportedUser.isDeleted() ? "DELETED" : "ACTIVE");

            if (userRatingDAO != null) {
                List<UserRatingDO> ratings = userRatingDAO.getRemarkListForUser(reportedUser);
                if (ratings != null && !ratings.isEmpty()) {
                    averageRating = ratings.stream().mapToDouble(UserRatingDO::getRatingValue).average().orElse(0.0);
                }
            }
        }

        List<ReportDiscussionDO> discussions = reportDiscussionDAO.findByReportUserDOOrderBySentTimeAsc(r);
        List<DiscussionMessageDTO> msgList = new ArrayList<>();
        if (discussions != null) {
            msgList = discussions.stream().map(d -> DiscussionMessageDTO.builder()
                    .discussionId(d.getDiscussionId() != null ? String.valueOf(d.getDiscussionId()) : "")
                    .senderUserId(d.getSenderUserDO() != null ? HashIdUtil.encode(d.getSenderUserDO().getUserId()) : "")
                    .senderName(d.getSenderUserDO() != null ? d.getSenderUserDO().getFullName() : "Participant")
                    .message(d.getMessage())
                    .sentTime(d.getSentTime())
                    .build()).collect(Collectors.toList());
        }

        return AdminReportDetailDTO.builder()
                .reportId(s.getReportId())
                .reporterUserId(s.getReporterUserId())
                .reporterName(s.getReporterName())
                .reporterEmail(s.getReporterEmail())
                .reportedUserId(s.getReportedUserId())
                .reportedUserName(s.getReportedUserName())
                .reportedUserEmail(s.getReportedUserEmail())
                .reportedUserTotalReportsReceived(totalReportsReceived)
                .reportedUserRating(averageRating)
                .reportedUserStatus(userStatus)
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
                .discussionMessages(msgList)
                .build();
    }

    private Long parseReportId(String idStr) {
        if (idStr == null || idStr.trim().isEmpty()) return null;
        try {
            Long decoded = HashIdUtil.decodeOrParse(idStr.trim());
            if (decoded != null) return decoded;
        } catch (Exception ignored) {}
        try {
            return Long.parseLong(idStr.trim());
        } catch (NumberFormatException ignored) {}
        return null;
    }
}
