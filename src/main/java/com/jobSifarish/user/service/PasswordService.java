package com.jobSifarish.user.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.user.dto.ChangePassword;
import com.jobSifarish.user.dto.ChangePasswordRequest;
import com.jobSifarish.user.dto.ForgotPasswordResetRequest;
import com.jobSifarish.user.dto.ForgotPasswordSendOtpRequest;
import com.jobSifarish.user.dto.ForgotPasswordVerifyOtpRequest;
import org.springframework.http.ResponseEntity;

public interface PasswordService {

    ResponseEntity<ApiResponse<Void>> sendForgotPasswordOtp(ForgotPasswordSendOtpRequest request);

    ResponseEntity<ApiResponse<Void>> verifyForgotPasswordOtp(ForgotPasswordVerifyOtpRequest request);

    ResponseEntity<ApiResponse<Void>> resetForgotPassword(ForgotPasswordResetRequest request);

    ResponseEntity<ApiResponse<Void>> sendChangePasswordOtp();

    ResponseEntity<ApiResponse<Void>> changePassword(ChangePasswordRequest requestBody);

    ResponseEntity<String> forgotChangePassword(ChangePassword requestBody) throws Exception;
}
