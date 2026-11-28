package com.jobSifarish.service;

import com.jobSifarish.dto.PlatformMetricsDTO;
import com.jobSifarish.dto.response.ApiResponse;
import org.springframework.http.ResponseEntity;

public interface DashboardService {

    ResponseEntity<ApiResponse<PlatformMetricsDTO>> getPlatformMetrics();
}