package com.jobSifarish.controller;

import com.jobSifarish.dto.MentorVerificationDecisionRequestDTO;
import com.jobSifarish.dto.MentorVerificationItemDTO;
import com.jobSifarish.dto.RemarksRequestDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.service.MentorVerificationAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsAdmin;
import com.jobSifarish.security.annotation.admin.IsStaff;
import com.jobSifarish.security.annotation.admin.IsSupport;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/mentor/verifications")
@RequiredArgsConstructor
@Tag(name = "Admin - Mentor Verifications", description = "Review mentor applications: approve, reject, revoke")
public class MentorVerificationController {

    private final MentorVerificationAdminService verificationService;

    @Operation(summary = "List mentor verification requests", description = "Status: PENDING, APPROVED, REJECTED, REVOKED, ALL")
    @GetMapping
    @IsSupport
    public ResponseEntity<ApiResponse<List<MentorVerificationItemDTO>>> list(
            @Parameter(description = "Keyword matching name, email, phone, headline or city") @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Mentor verification requests retrieved",
                verificationService.list(query, status, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get a request by its requestId (as returned by the list)")
    @GetMapping("/{requestId}")
    @IsSupport
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> get(@PathVariable String requestId) {
        return ResponseEntity.ok(ApiResponse.success("Mentor verification retrieved", verificationService.getByRequestId(requestId)));
    }

    @Operation(summary = "Find the request of a user", description = "By encrypted/numeric user id or email")
    @GetMapping("/by-user/{userIdOrEmail}")
    @IsSupport
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> getByUser(@PathVariable String userIdOrEmail) {
        return ResponseEntity.ok(ApiResponse.success("Mentor verification retrieved", verificationService.getByUser(userIdOrEmail)));
    }

    @Operation(summary = "Approve or reject a PENDING request", description = "Rejection requires remarks (shown to the applicant).")
    @PatchMapping("/{requestId}")
    @IsStaff
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> decide(
            @PathVariable String requestId,
            @Valid @RequestBody MentorVerificationDecisionRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Mentor verification decided", verificationService.decide(requestId, request)));
    }

    @Operation(summary = "Revoke an APPROVED mentor", description = "Disables hosting and cancels + refunds the mentor's upcoming sessions.")
    @PostMapping("/{requestId}/revoke")
    @IsAdmin
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> revoke(
            @PathVariable String requestId,
            @Valid @RequestBody RemarksRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Mentor verification revoked", verificationService.revoke(requestId, request.getRemarks().trim())));
    }
}
