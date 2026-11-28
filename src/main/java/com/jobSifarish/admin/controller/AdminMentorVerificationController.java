package com.jobSifarish.admin.controller;

import com.jobSifarish.admin.dto.MentorVerificationDecisionRequestDTO;
import com.jobSifarish.admin.dto.MentorVerificationItemDTO;
import com.jobSifarish.admin.service.AdminMentorVerificationService;
import com.jobSifarish.dto.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise REST controller for Administrative review and verification of platform mentors.
 * Allows administrators to inspect candidate credentials (LinkedIn, GitHub, Portfolio, work history, skills)
 * and approve or decline mentor verification requests.
 */
@RestController
@RequestMapping("/api/admin/mentor/verifications")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Tag(name = "Admin - Mentor Verifications", description = "Admin operations to audit, review credentials, and approve/reject mentor verification applications")
public class AdminMentorVerificationController {

    private final AdminMentorVerificationService verificationService;

    @Operation(
            summary = "List Mentor Verification Requests",
            description = "Paginated exploration of mentor verification requests with keyword query and status filter (PENDING, APPROVED, REJECTED, ALL)"
    )
    @GetMapping
    public ResponseEntity<ApiResponse<List<MentorVerificationItemDTO>>> getMentorVerifications(
            @Parameter(description = "Keyword search matching candidate name, email, phone, headline, or city")
            @RequestParam(required = false) String query,
            @Parameter(description = "Status filter: PENDING, APPROVED, REJECTED, ALL")
            @RequestParam(defaultValue = "ALL") String status,
            @Parameter(description = "1-based page number")
            @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "Records per page")
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return verificationService.getMentorVerifications(query, status, pageNo, noOfRecords);
    }

    @Operation(
            summary = "Get Mentor Verification Details",
            description = "Retrieves complete candidate dossier (LinkedIn, GitHub, Portfolio, experiences, skills, educations) by request ID, 36-char user UUID, or email"
    )
    @GetMapping("/{identifier}")
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> getMentorVerificationDetail(
            @Parameter(description = "Request ID, 36-character user public UUID, or candidate email address")
            @PathVariable String identifier) {
        return verificationService.getMentorVerificationDetail(identifier);
    }

    @Operation(
            summary = "Approve or Reject Mentor Verification",
            description = "Decides candidate mentor verification request. Updates verification badges, session availability, and dispatches real-time notification to candidate"
    )
    @PatchMapping("/{identifier}")
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> decideMentorVerification(
            @Parameter(description = "Request ID, 36-character user public UUID, or candidate email address")
            @PathVariable String identifier,
            @Valid @RequestBody MentorVerificationDecisionRequestDTO request,
            HttpServletRequest httpServletRequest) {
        return verificationService.decideMentorVerification(identifier, request, httpServletRequest);
    }
}
