package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.SessionAdminService;
import com.jobSifarish.session.dto.PlatformSessionSummaryDTO;
import com.jobSifarish.session.dto.SessionStatusUpdateDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsAdmin;
import com.jobSifarish.security.annotation.admin.IsSupport;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/sessions")
@RequiredArgsConstructor
@Tag(name = "Sessions & Mentorship Meets", description = "Inspect all live consultations; cancel (with refund) or complete (starts payout hold)")
public class SessionController {

    private final SessionAdminService sessionService;

    @Operation(summary = "List all platform sessions",
            description = "Status filter: ALL, DISPUTED, REQUESTED, ACCEPTED, REJECTED, CONFIRMED, RESCHEDULE_REQUESTED, COMPLETED, CANCELLED, EXPIRED. Unknown values return 400.")
    @GetMapping
    @IsSupport
    public ResponseEntity<ApiResponse<List<PlatformSessionSummaryDTO>>> getSessions(
            @Parameter(description = "Keyword matching topic, mentor or learner name/email") @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Sessions fetched successfully", sessionService.getSessions(query, status, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get full session details")
    @GetMapping("/{sessionId}")
    @IsSupport
    public ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> getSessionDetail(@PathVariable String sessionId) {
        return ResponseEntity.ok(ApiResponse.success("Session retrieved successfully", sessionService.getSessionDetail(sessionId)));
    }

    @Operation(summary = "Cancel or complete a session (ADMIN only, affects money)",
            description = "CANCELLED: allowed from REQUESTED/ACCEPTED/CONFIRMED/RESCHEDULE_REQUESTED, refunds a captured payment via the gateway that took it. "
                    + "COMPLETED: allowed from CONFIRMED after start time, moves the payment into the payout hold.")
    @PatchMapping("/{sessionId}/status")
    @IsAdmin
    public ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> updateSessionStatus(
            @PathVariable String sessionId,
            @Valid @RequestBody SessionStatusUpdateDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Session status updated", sessionService.updateSessionStatus(sessionId, request)));
    }
}
