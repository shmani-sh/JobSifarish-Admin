package com.jobSifarish.controller;

import com.jobSifarish.dto.ReportDecisionRequestDTO;
import com.jobSifarish.dto.ReportDetailDTO;
import com.jobSifarish.dto.ReportSummaryDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.ReportModerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsStaff;
import com.jobSifarish.security.annotation.admin.IsSupport;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "Admin - Reports & Moderation", description = "Reported user profiles, discussion transcripts and moderation decisions")
public class ReportController {

    private final ReportModerationService reportService;

    @Operation(summary = "List user reports", description = "Status: ALL, ACTIVE, OPEN, UNDER_REVIEW, RESOLVED, WITHDRAWN, DISMISSED")
    @GetMapping
    @IsSupport
    public ResponseEntity<ApiResponse<List<ReportSummaryDTO>>> getReports(
            @Parameter(description = "Keyword matching reporter/reported names, emails, comment or type") @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String reportType,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("User reports retrieved successfully",
                reportService.getReports(query, status, reportType, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get report dossier")
    @GetMapping("/{reportId}")
    @IsSupport
    public ResponseEntity<ApiResponse<ReportDetailDTO>> getReportDetail(@PathVariable String reportId) {
        return ResponseEntity.ok(ApiResponse.success("Report details retrieved", reportService.getReportDetail(reportId)));
    }

    @Operation(summary = "Decide an ACTIVE report",
            description = "DISMISS, RESOLVE, WARN_USER (notifies the user) or SUSPEND_USER (blocks, logs out, cancels & refunds upcoming sessions).")
    @PatchMapping("/{reportId}/decision")
    @IsStaff
    public ResponseEntity<ApiResponse<ReportDetailDTO>> decideReport(
            @PathVariable String reportId,
            @Valid @RequestBody ReportDecisionRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Report decision applied", reportService.decideReport(reportId, request)));
    }
}
