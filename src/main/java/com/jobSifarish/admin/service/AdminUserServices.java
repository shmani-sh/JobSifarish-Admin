package com.jobSifarish.admin.service;

import com.jobSifarish.admin.dto.*;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.user.dto.LoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface AdminUserServices {

    // =========================================================================
    // Modernized Admin Auth & User Management APIs
    // =========================================================================

    ResponseEntity<ApiResponse<LoginResponse>> adminLogin(LoginRequest request);

    ResponseEntity<ApiResponse<AdminUserSummaryDTO>> adminSignup(AdminSignupRequestDTO request);

    default ResponseEntity<ApiResponse<List<AdminUserSummaryDTO>>> getUsers(
            String query, String role, String status, int pageNo, int noOfRecords) {
        return getUsers(query, role, status, null, null, "userId", "DESC", pageNo, noOfRecords);
    }

    ResponseEntity<ApiResponse<List<AdminUserSummaryDTO>>> getUsers(
            String query,
            String role,
            String status,
            Boolean mentorVerified,
            Boolean emailVerified,
            String sortBy,
            String sortDir,
            int pageNo,
            int noOfRecords);

    ResponseEntity<ApiResponse<AdminUserSummaryDTO>> softDeleteUser(String identifier, String remarks);

    ResponseEntity<ApiResponse<AdminUserSummaryDTO>> restoreUser(String identifier, String remarks);

    ResponseEntity<ApiResponse<AdminUserDetailDTO>> getUserDetail(String identifier);

    ResponseEntity<ApiResponse<AdminUserSummaryDTO>> updateUserStatus(String identifier, AdminUserStatusUpdateRequestDTO request);

    ResponseEntity<ApiResponse<AdminUserDetailDTO>> updateUserProfile(String identifier, AdminUserProfileUpdateRequestDTO request);

    ResponseEntity<ApiResponse<AdminUserDetailDTO>> getAdminSelfProfile(HttpServletRequest request);

    ResponseEntity<ApiResponse<AdminUserDetailDTO>> updateAdminSelfProfile(HttpServletRequest request, AdminUserProfileUpdateRequestDTO dto);
}
