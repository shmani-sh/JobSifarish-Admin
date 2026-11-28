package com.jobSifarish.service;

import com.jobSifarish.dto.*;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.user.dto.LoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface UserServices {

    // =========================================================================
    // Modernized Admin Auth & User Management APIs
    // =========================================================================

    ResponseEntity<ApiResponse<LoginResponse>> adminLogin(LoginRequest request);

    ResponseEntity<ApiResponse<UserSummaryDTO>> adminSignup(SignupRequestDTO request);

    default ResponseEntity<ApiResponse<List<UserSummaryDTO>>> getUsers(
            String query, String role, String status, int pageNo, int noOfRecords) {
        return getUsers(query, role, status, null, null, "userId", "DESC", pageNo, noOfRecords);
    }

    ResponseEntity<ApiResponse<List<UserSummaryDTO>>> getUsers(
            String query,
            String role,
            String status,
            Boolean mentorVerified,
            Boolean emailVerified,
            String sortBy,
            String sortDir,
            int pageNo,
            int noOfRecords);

    ResponseEntity<ApiResponse<UserSummaryDTO>> softDeleteUser(String identifier, String remarks);

    ResponseEntity<ApiResponse<UserSummaryDTO>> restoreUser(String identifier, String remarks);

    ResponseEntity<ApiResponse<UserDetailDTO>> getUserDetail(String identifier);

    ResponseEntity<ApiResponse<UserSummaryDTO>> updateUserStatus(String identifier, UserStatusUpdateRequestDTO request);

    ResponseEntity<ApiResponse<UserDetailDTO>> updateUserProfile(String identifier, UserProfileUpdateRequestDTO request);

    ResponseEntity<ApiResponse<UserDetailDTO>> getAdminSelfProfile(HttpServletRequest request);

    ResponseEntity<ApiResponse<UserDetailDTO>> updateAdminSelfProfile(HttpServletRequest request, UserProfileUpdateRequestDTO dto);
}
