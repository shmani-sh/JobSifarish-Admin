package com.jobSifarish.controller;

import com.jobSifarish.admin.dto.ChangePasswordRequestDTO;
import com.jobSifarish.dto.*;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.security.annotation.admin.IsAdmin;
import com.jobSifarish.security.annotation.admin.IsAnyStaff;
import com.jobSifarish.security.annotation.admin.IsStaff;
import com.jobSifarish.security.annotation.admin.IsSupport;
import com.jobSifarish.service.AdminAuthService;
import com.jobSifarish.service.UserAdminService;
import com.jobSifarish.user.dto.LoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
import com.jobSifarish.user.dto.RefreshTokenRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Users & Governance", description = "Staff authentication, user directory, 360° inspection and account moderation")
public class UserController {

    private final AdminAuthService authService;
    private final UserAdminService userService;

    // ---------------------------------------------------------------- authentication

    @Operation(summary = "Staff login",
            description = "Internal staff accounts only (ADMIN, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE in public.admin_user_model). Locked for 15 minutes after 5 failed attempts.")
    @PostMapping("/auth/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Login successful", authService.login(request)));
    }

    @Operation(summary = "Refresh the access token", description = "Rotates the admin refresh token; re-checks active / role / block status.")
    @PostMapping("/auth/refresh")
    public ResponseEntity<ApiResponse<LoginResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Token refreshed", authService.refresh(request.getRefreshToken())));
    }

    @Operation(summary = "Logout", description = "Revokes both active access tokens and refresh tokens of the current staff account.")
    @PostMapping("/auth/logout")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<Void>> logout() {
        authService.logout();
        return ResponseEntity.ok(ApiResponse.messageOnly("Logged out"));
    }

    @Operation(summary = "Change my password", description = "Changes the password of the currently authenticated staff account and revokes active access & refresh tokens.")
    @PostMapping("/auth/change-password")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequestDTO request) {
        authService.changePassword(request);
        return ResponseEntity.ok(ApiResponse.messageOnly("Password updated successfully"));
    }

    @Operation(summary = "Create a staff account (ADMIN only)",
            description = "Creates an ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE account in public.admin_user_model. Not public: requires an authenticated administrator.")
    @PostMapping("/auth/signup")
    @IsAdmin
    public ResponseEntity<ApiResponse<UserSummaryDTO>> createStaffAccount(@Valid @RequestBody SignupRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Staff account created", authService.createStaffAccount(request)));
    }

    // ---------------------------------------------------------------- self profile

    @Operation(summary = "Get my profile")
    @GetMapping("/profile")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<UserDetailDTO>> getProfile() {
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved", userService.getSelfProfile()));
    }

    @Operation(summary = "Update my profile", description = "Contact details only; role / block / verification cannot be self-edited.")
    @PutMapping("/profile")
    @IsAnyStaff
    public ResponseEntity<ApiResponse<UserDetailDTO>> updateProfile(@Valid @RequestBody UserProfileUpdateRequestDTO dto) {
        return ResponseEntity.ok(ApiResponse.success("Profile updated", userService.updateSelfProfile(dto)));
    }

    // ---------------------------------------------------------------- directory

    @Operation(summary = "Search the user directory",
            description = "Status: ALL, ACTIVE, BLOCKED, REPORTED, DELETED. Role: ALL, USER, RECRUITER, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE, ADMIN. Analysis filters: joinedFrom/joinedTo, activeFrom/activeTo, activity (ACTIVE, INACTIVE, NEVER_RETURNED with activeWithinDays), city, state, country, gender, userType (MENTOR, LEARNER), hasPaid, hasBookedSession, googleAccount, memberForMinDays/memberForMaxDays.")
    @GetMapping("/platform-users")
    @IsSupport
    public ResponseEntity<ApiResponse<List<UserSummaryDTO>>> getUsers(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String role,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) Boolean mentorVerified,
            @RequestParam(required = false) Boolean emailVerified,
            @org.springdoc.core.annotations.ParameterObject com.jobSifarish.analytics.UserFilter filter,
            @Parameter(description = "userId, fullName, email, rating, joined, memberFor, lastActive, lastLogin") @RequestParam(defaultValue = "userId") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Users retrieved successfully",
                userService.getUsers(query, role, status, mentorVerified, emailVerified, filter, sortBy, sortDir, pageNo, noOfRecords)));
    }

    @Operation(summary = "View a user's 360° profile")
    @GetMapping("/platform-users/{userId}")
    @IsSupport
    public ResponseEntity<ApiResponse<UserDetailDTO>> getUserDetail(@PathVariable String userId) {
        return ResponseEntity.ok(ApiResponse.success("User profile retrieved", userService.getUserDetail(userId)));
    }

    // ---------------------------------------------------------------- moderation

    @Operation(summary = "Block / unblock (OPERATIONS / COMPLIANCE / ADMIN) or delete / restore (ADMIN) an account",
            description = "Blocking logs the user out everywhere and cancels + refunds their upcoming sessions. Remarks required.")
    @PatchMapping("/platform-users/{userId}/status")
    @IsStaff
    public ResponseEntity<ApiResponse<UserSummaryDTO>> updateUserStatus(
            @PathVariable String userId,
            @Valid @RequestBody UserStatusUpdateRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Account status updated", userService.updateUserStatus(userId, request)));
    }

    @Operation(summary = "Soft delete an account (ADMIN)")
    @DeleteMapping("/platform-users/{userId}")
    @IsAdmin
    public ResponseEntity<ApiResponse<UserSummaryDTO>> softDeleteUser(
            @PathVariable String userId,
            @Parameter(description = "Reason (required, audit log)") @RequestParam String remarks) {
        return ResponseEntity.ok(ApiResponse.success("Account deactivated", userService.softDelete(userId, remarks)));
    }

    @Operation(summary = "Restore a soft-deleted account (ADMIN)")
    @PatchMapping("/platform-users/{userId}/restore")
    @IsAdmin
    public ResponseEntity<ApiResponse<UserSummaryDTO>> restoreUser(
            @PathVariable String userId,
            @Valid @RequestBody RemarksRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Account restored", userService.restore(userId, request.getRemarks())));
    }

    @Operation(summary = "Edit a user's profile details or role (ADMIN)",
            description = "Block status and mentor verification are changed through their own endpoints.")
    @PutMapping("/platform-users/{userId}/profile")
    @IsAdmin
    public ResponseEntity<ApiResponse<UserDetailDTO>> updateUserProfile(
            @PathVariable String userId,
            @Valid @RequestBody UserProfileUpdateRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("User profile updated", userService.updateUserProfile(userId, request)));
    }

    // ---------------------------------------------------------------- strikes & booking cooldown (v2.1.0)

    @Operation(summary = "View cancellation strike history & active cooldown for a user")
    @GetMapping("/platform-users/{userId}/strikes")
    @IsSupport
    public ResponseEntity<ApiResponse<UserStrikeSummaryDTO>> getUserStrikes(
            @PathVariable String userId,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.success("User strikes retrieved", userService.getUserStrikes(userId, pageNo, noOfRecords)));
    }

    @Operation(summary = "Clear an active booking cooldown for a user (ADMIN)")
    @PostMapping("/platform-users/{userId}/clear-cooldown")
    @IsAdmin
    public ResponseEntity<ApiResponse<UserSummaryDTO>> clearBookingCooldown(
            @PathVariable String userId,
            @Valid @RequestBody RemarksRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Booking cooldown cleared", userService.clearBookingCooldown(userId, request.getRemarks())));
    }
}
