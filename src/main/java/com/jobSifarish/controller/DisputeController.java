package com.jobSifarish.controller;

import com.jobSifarish.dto.DisputeCountsDTO;
import com.jobSifarish.dto.DisputeItemDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.DisputeQueueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsSupport;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/disputes")
@RequiredArgsConstructor
@IsSupport
@Tag(name = "Admin - Dispute Queue", description = "All raised issues in one place: user reports, job reports and session payment disputes")
public class DisputeController {

    private final DisputeQueueService disputeQueueService;

    @Operation(summary = "Unified dispute queue",
            description = "type: ALL, USER_REPORT, JOB_REPORT, SESSION_PAYMENT. status: OPEN (default), CLOSED, ALL. "
                    + "Each item carries the endpoint to open and decide it.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<DisputeItemDTO>>> list(
            @RequestParam(defaultValue = "ALL") String type,
            @RequestParam(defaultValue = "OPEN") String status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Dispute queue retrieved", disputeQueueService.list(type, status, pageNo, noOfRecords)));
    }

    @Operation(summary = "Open item counts per source")
    @GetMapping("/counts")
    public ResponseEntity<ApiResponse<DisputeCountsDTO>> counts() {
        return ResponseEntity.ok(ApiResponse.success("Open dispute counts", disputeQueueService.openCounts()));
    }
}
