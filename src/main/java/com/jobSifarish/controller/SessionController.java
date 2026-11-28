package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.SessionService;
import com.jobSifarish.session.dto.PlatformSessionSummaryDTO;
import com.jobSifarish.session.dto.SessionStatusUpdateDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/sessions")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Tag(name = "Sessions & Mentorship Meets", description = "Admin operations to inspect all 1-to-1 live consultations, scheduled meets, statuses, and dispute resolution")
public class SessionController {

    private final SessionService sessionService;

    @Operation(summary = "List all platform sessions", description = "Paginated list of all scheduled, completed, and disputed sessions with search query and status filters")
    @GetMapping
    public ResponseEntity<ApiResponse<List<PlatformSessionSummaryDTO>>> getSessions(
            @Parameter(description = "Keyword search matching session topic, mentor name/email, or learner name/email")
            @RequestParam(required = false) String query,
            @Parameter(description = "Session status: ALL, REQUESTED, SCHEDULED, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED, DISPUTED")
            @RequestParam(defaultValue = "ALL") String status,
            @Parameter(description = "1-based page number")
            @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "Records per page")
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return sessionService.getSessions(query, status, pageNo, noOfRecords);
    }

    @Operation(summary = "Get full session details", description = "360° inspection of meeting details, Google Meet link, participants, payment, and rating")
    @GetMapping("/{sessionId}")
    public ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> getSessionDetail(
            @Parameter(description = "Session ID (HashID or numeric sequence)")
            @PathVariable String sessionId) {
        return sessionService.getSessionDetail(sessionId);
    }

    @Operation(summary = "Update session status", description = "Admin updates or cancels meeting status with administrative audit remarks")
    @PatchMapping("/{sessionId}/status")
    public ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> updateSessionStatus(
            @Parameter(description = "Session ID (HashID or numeric sequence)")
            @PathVariable String sessionId,
            @Valid @RequestBody SessionStatusUpdateDTO request) {
        return sessionService.updateSessionStatus(sessionId, request);
    }
}