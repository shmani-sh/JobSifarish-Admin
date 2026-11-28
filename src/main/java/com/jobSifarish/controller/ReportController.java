package com.jobSifarish.controller;

import com.jobSifarish.dto.ReportDecisionRequestDTO;
import com.jobSifarish.dto.ReportDetailDTO;
import com.jobSifarish.dto.ReportSummaryDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/reports")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Tag(name = "Admin - Reports & Moderation", description = "Admin operations to inspect reported user profiles, audit dispute discussions, and execute moderation decisions")
public class ReportController {

    private final ReportService reportService;

    @Operation(
            summary = "List Platform User Reports",
            description = "Paginated exploration of reports submitted across the platform with optional keyword search and status filter"
    )
    @GetMapping
    public ResponseEntity<ApiResponse<List<ReportSummaryDTO>>> getReports(
            @Parameter(description = "Keyword search matching reporter/reported user names, emails, comment, or report type")
            @RequestParam(required = false) String query,
            @Parameter(description = "Status filter: ALL, ACTIVE, RESOLVED, WITHDRAWN, DISMISSED")
            @RequestParam(defaultValue = "ALL") String status,
            @Parameter(description = "Report category: HARASSMENT, SPAM, FAKE_PROFILE, INAPPROPRIATE_CONTENT, ALL")
            @RequestParam(defaultValue = "ALL") String reportType,
            @Parameter(description = "1-based page number")
            @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "Records per page")
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return reportService.getReports(query, status, reportType, pageNo, noOfRecords);
    }

    @Operation(
            summary = "Get User Report Dossier",
            description = "Retrieves full report details including reporter, accused user history, complaint, and dispute discussion transcript"
    )
    @GetMapping("/{reportId}")
    public ResponseEntity<ApiResponse<ReportDetailDTO>> getReportDetail(
            @Parameter(description = "Report ID (36-char encrypted HashID or numeric sequence)")
            @PathVariable String reportId) {
        return reportService.getReportDetail(reportId);
    }

    @Operation(
            summary = "Execute Report Moderation Decision",
            description = "Applies admin resolution: DISMISS, RESOLVE, WARN_USER, or SUSPEND_USER with audit remarks"
    )
    @PatchMapping("/{reportId}/decision")
    public ResponseEntity<ApiResponse<ReportDetailDTO>> decideReport(
            @Parameter(description = "Report ID (36-char encrypted HashID or numeric sequence)")
            @PathVariable String reportId,
            @Valid @RequestBody ReportDecisionRequestDTO request,
            HttpServletRequest httpRequest) {
        return reportService.decideReport(reportId, request, httpRequest);
    }
}
