package com.jobSifarish.controller;

import com.jobSifarish.dto.PlatformMetricsDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsAnyStaff;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@IsAnyStaff
@Tag(name = "Dashboard & Analytics", description = "Platform KPI overview")
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "Platform overview metrics", description = "Financial figures are included for ADMIN and FINANCE accounts")
    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<PlatformMetricsDTO>> getPlatformMetrics() {
        return ResponseEntity.ok(ApiResponse.success("Platform metrics retrieved", dashboardService.getPlatformMetrics()));
    }
}
