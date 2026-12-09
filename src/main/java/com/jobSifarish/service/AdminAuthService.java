package com.jobSifarish.service;

import com.jobSifarish.admin.dto.ChangePasswordRequestDTO;
import com.jobSifarish.dto.SignupRequestDTO;
import com.jobSifarish.dto.UserSummaryDTO;
import com.jobSifarish.user.dto.LoginRequest;
import com.jobSifarish.user.dto.LoginResponse;

public interface AdminAuthService {

    LoginResponse login(LoginRequest request);

    LoginResponse refresh(String refreshToken);

    void logout();

    void changePassword(ChangePasswordRequestDTO request);

    UserSummaryDTO createStaffAccount(SignupRequestDTO request);
}
