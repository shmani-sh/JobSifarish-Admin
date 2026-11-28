package com.jobSifarish.service;

import com.jobSifarish.dto.ReportDecisionRequestDTO;
import com.jobSifarish.dto.ReportDetailDTO;
import com.jobSifarish.dto.ReportSummaryDTO;
import com.jobSifarish.dto.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface ReportService {
    ResponseEntity<ApiResponse<List<ReportSummaryDTO>>> getReports(String query, String status, String reportType, int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<ReportDetailDTO>> getReportDetail(String reportId);

    ResponseEntity<ApiResponse<ReportDetailDTO>> decideReport(String reportId, ReportDecisionRequestDTO request, HttpServletRequest httpRequest);
}
