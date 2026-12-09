package com.jobSifarish.controller;

import com.jobSifarish.dto.StaffRoleUpdateRequestDTO;
import com.jobSifarish.dto.UserDetailDTO;
import com.jobSifarish.dto.UserStatusUpdateRequestDTO;
import com.jobSifarish.dto.UserSummaryDTO;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.security.annotation.admin.IsAdmin;
import com.jobSifarish.service.StaffAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/staff")
@RequiredArgsConstructor
@IsAdmin
@Tag(name = "Admin - Staff Governance", description = "Inspect, block/unblock, soft-delete/restore, and update roles of internal staff accounts (ADMIN only)")
public class StaffController {

    private final StaffAdminService staffService;

    @Operation(summary = "List internal staff accounts (ADMIN only)",
            description = "Status: ALL, ACTIVE, BLOCKED, INACTIVE, DELETED. Role: ALL, ADMIN, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<UserSummaryDTO>>> listStaff(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String role,
            @RequestParam(defaultValue = "ALL") String status,
            @Parameter(description = "adminId, fullName, email, role") @RequestParam(defaultValue = "adminId") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        Page<UserSummaryDTO> page = staffService.listStaff(query, role, status, sortBy, sortDir, pageNo, noOfRecords);
        return ResponseEntity.ok(ApiResponse.page("Staff accounts retrieved successfully", page));
    }

    @Operation(summary = "View a staff account profile (ADMIN only)")
    @GetMapping("/{staffId}")
    public ResponseEntity<ApiResponse<UserDetailDTO>> getStaffDetail(@PathVariable String staffId) {
        return ResponseEntity.ok(ApiResponse.success("Staff profile retrieved", staffService.getStaffDetail(staffId)));
    }

    @Operation(summary = "Block / unblock or soft delete / restore a staff account (ADMIN only)",
            description = "Blocking or deleting immediately revokes active access and refresh tokens. Self-moderation and removing the last active ADMIN are blocked.")
    @PatchMapping("/{staffId}/status")
    public ResponseEntity<ApiResponse<UserSummaryDTO>> updateStaffStatus(
            @PathVariable String staffId,
            @Valid @RequestBody UserStatusUpdateRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Staff status updated", staffService.updateStaffStatus(staffId, request)));
    }

    @Operation(summary = "Change a staff account's role (ADMIN only)",
            description = "Updates role between ADMIN, FINANCE, OPERATIONS, SUPPORT, and COMPLIANCE, and revokes active tokens. Self-edit and demoting the last active ADMIN are blocked.")
    @PatchMapping("/{staffId}/role")
    public ResponseEntity<ApiResponse<UserDetailDTO>> updateStaffRole(
            @PathVariable String staffId,
            @Valid @RequestBody StaffRoleUpdateRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Staff role updated", staffService.updateStaffRole(staffId, request)));
    }
}
