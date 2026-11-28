package com.jobSifarish.admin.controller;

import com.jobSifarish.admin.dto.*;
import com.jobSifarish.admin.service.AdminUserServices;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.user.dto.LoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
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
 * Enterprise REST controller for Administrative authentication, self-profile management,
 * global user directory exploration, user profile inspection, and account moderation (block/unblock).
 */
@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Tag(name = "Admin - Users & Governance", description = "Admin authentication, directory discovery, 360° user inspection, profile editing, and moderation actions")
public class AdminUserController {

    private final AdminUserServices adminServices;

    // =========================================================================
    // 1. ADMIN AUTHENTICATION & ONBOARDING APIS
    // =========================================================================

    @Operation(summary = "Administrator Login", description = "Authenticates an administrator or moderator account and issues JWT access and refresh tokens")
    @PostMapping("/auth/login")
    public ResponseEntity<ApiResponse<LoginResponse>> adminLogin(
            @Valid @RequestBody LoginRequest request) {
        return adminServices.adminLogin(request);
    }

    @Operation(summary = "Administrator Signup / Provisioning", description = "Provisions a new administrator or moderator account with designated role")
    @PostMapping("/auth/signup")
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> adminSignup(
            @Valid @RequestBody AdminSignupRequestDTO request) {
        return adminServices.adminSignup(request);
    }

    // =========================================================================
    // 2. ADMIN SELF PROFILE APIS
    // =========================================================================

    @Operation(summary = "Get Authenticated Admin Profile", description = "Retrieves profile and administrative permissions of currently logged-in administrator")
    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> getAdminProfile(HttpServletRequest request) {
        return adminServices.getAdminSelfProfile(request);
    }

    @Operation(summary = "Update Authenticated Admin Profile", description = "Updates personal contact and profile details of currently logged-in administrator")
    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> updateAdminProfile(
            HttpServletRequest request,
            @RequestBody AdminUserProfileUpdateRequestDTO dto) {
        return adminServices.updateAdminSelfProfile(request, dto);
    }

    // =========================================================================
    // 3. USER DIRECTORY & 360° INSPECTION APIS
    // =========================================================================

    @Operation(summary = "Search & Filter Platform Users Directory", description = "Paginated exploration of platform users with keyword query (name/email/phone/city/headline), role filter, status filter (ACTIVE, BLOCKED, REPORTED, DELETED, ALL), verification flags, and custom sorting")
    @GetMapping("/platform-users")
    public ResponseEntity<ApiResponse<List<AdminUserSummaryDTO>>> getUsers(
            @Parameter(description = "Keyword query matching name, email, phone, headline, city, state, or country")
            @RequestParam(required = false) String query,
            @Parameter(description = "Role filter (USER, ADMIN, RECRUITER, MODERATOR, ALL)")
            @RequestParam(defaultValue = "ALL") String role,
            @Parameter(description = "Account status filter (ACTIVE, BLOCKED, REPORTED, DELETED, ALL)")
            @RequestParam(defaultValue = "ALL") String status,
            @Parameter(description = "Filter by mentor verification status")
            @RequestParam(required = false) Boolean mentorVerified,
            @Parameter(description = "Filter by email verification status")
            @RequestParam(required = false) Boolean emailVerified,
            @Parameter(description = "Sort field (userId, fullName, email, rating, createdAt)")
            @RequestParam(defaultValue = "userId") String sortBy,
            @Parameter(description = "Sort direction (ASC, DESC)")
            @RequestParam(defaultValue = "DESC") String sortDir,
            @Parameter(description = "1-based page number")
            @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "Records per page")
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return adminServices.getUsers(query, role, status, mentorVerified, emailVerified, sortBy, sortDir, pageNo, noOfRecords);
    }

    @Operation(summary = "View Detailed User 360° Profile", description = "Retrieves comprehensive user details including verification status, ratings, reports count, and activity stats by 36-char UUID, email, or numeric ID")
    @GetMapping("/platform-users/{userId}")
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> getUserDetail(
            @Parameter(description = "36-character encrypted UUID, email address, or numeric user ID")
            @PathVariable String userId) {
        return adminServices.getUserDetail(userId);
    }

    @Operation(summary = "Soft Delete Platform User Account", description = "Deactivates a user account with audit remarks without losing relation data")
    @DeleteMapping("/platform-users/{userId}")
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> softDeleteUser(
            @Parameter(description = "36-character encrypted UUID, email address, or numeric user ID")
            @PathVariable String userId,
            @RequestParam(required = false, defaultValue = "Account deactivated by administrator") String remarks) {
        return adminServices.softDeleteUser(userId, remarks);
    }

    @Operation(summary = "Restore Soft-Deleted Platform User Account", description = "Restores a soft-deleted or deactivated user account to active standing")
    @PatchMapping("/platform-users/{userId}/restore")
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> restoreUser(
            @Parameter(description = "36-character encrypted UUID, email address, or numeric user ID")
            @PathVariable String userId,
            @RequestParam(required = false, defaultValue = "Account restored by administrator") String remarks) {
        return adminServices.restoreUser(userId, remarks);
    }

    // =========================================================================
    // 4. USER MODERATION & GOVERNANCE ACTIONS (BLOCK / UNBLOCK)
    // =========================================================================

    @Operation(summary = "Block or Unblock User Account", description = "Updates user account suspension status with administrative audit remarks")
    @PatchMapping("/platform-users/{userId}/status")
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> updateUserStatus(
            @Parameter(description = "36-character encrypted UUID, email address, or numeric user ID")
            @PathVariable String userId,
            @Valid @RequestBody AdminUserStatusUpdateRequestDTO request) {
        return adminServices.updateUserStatus(userId, request);
    }

    @Operation(summary = "Admin Update User Profile Details", description = "Allows administrator to edit user profile information, verification badges, or roles")
    @PutMapping("/platform-users/{userId}/profile")
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> updateUserProfile(
            @Parameter(description = "36-character encrypted UUID, email address, or numeric user ID")
            @PathVariable String userId,
            @RequestBody AdminUserProfileUpdateRequestDTO request) {
        return adminServices.updateUserProfile(userId, request);
    }
}
