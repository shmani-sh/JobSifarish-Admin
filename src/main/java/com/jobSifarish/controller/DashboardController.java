package com.jobSifarish.controller;

import com.jobSifarish.dto.PlatformMetricsDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Tag(name = "Dashboard & Analytics", description = "Platform 360° KPI Overview Metrics for Administrator Dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "Get platform 360° overview metrics", description = "Aggregated counts of users, active jobs, sessions held, reports, and financial volumes")
    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<PlatformMetricsDTO>> getPlatformMetrics() {
        return dashboardService.getPlatformMetrics();
    }
}