package com.jobSifarish.service;

import com.jobSifarish.dto.ReportDecisionRequestDTO;
import com.jobSifarish.dto.ReportDetailDTO;
import com.jobSifarish.dto.ReportSummaryDTO;
import com.jobSifarish.exception.BusinessException;
import org.springframework.data.domain.Page;

import java.util.Locale;

public interface ReportModerationService {

    enum ReportDecision {
        DISMISS("DISMISSED", "DISMISSED"),
        RESOLVE("RESOLVED", "RESOLVED"),
        WARN_USER("RESOLVED", "WARNED"),
        SUSPEND_USER("RESOLVED", "SUSPENDED");

        public final String resultingStatus;
        public final String resolutionAction;

        ReportDecision(String resultingStatus, String resolutionAction) {
            this.resultingStatus = resultingStatus;
            this.resolutionAction = resolutionAction;
        }

        public static ReportDecision parse(String value) {
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (RuntimeException e) {
                throw BusinessException.badRequest("Unsupported decision: " + value + ". Valid options: DISMISS, RESOLVE, WARN_USER, SUSPEND_USER");
            }
        }
    }

    Page<ReportSummaryDTO> getReports(String query, String status, String reportType, int pageNo, int noOfRecords);

    ReportDetailDTO getReportDetail(String reportId);

    ReportDetailDTO decideReport(String reportId, ReportDecisionRequestDTO request);
}
