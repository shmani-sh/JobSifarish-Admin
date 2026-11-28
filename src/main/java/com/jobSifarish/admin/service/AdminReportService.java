package com.jobSifarish.admin.service;

import com.jobSifarish.admin.dto.AdminReportDecisionRequestDTO;
import com.jobSifarish.admin.dto.AdminReportDetailDTO;
import com.jobSifarish.admin.dto.AdminReportSummaryDTO;
import com.jobSifarish.dto.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface AdminReportService {
    ResponseEntity<ApiResponse<List<AdminReportSummaryDTO>>> getReports(String query, String status, String reportType, int pageNo, int noOfRecords);
    ResponseEntity<ApiResponse<AdminReportDetailDTO>> getReportDetail(String reportId);
    ResponseEntity<ApiResponse<AdminReportDetailDTO>> decideReport(String reportId, AdminReportDecisionRequestDTO request, HttpServletRequest httpRequest);
}
