package com.jobSifarish.user.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.service.EmailService;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dto.ChangePassword;
import com.jobSifarish.user.dto.ChangePasswordRequest;
import com.jobSifarish.user.dto.ForgotPasswordResetRequest;
import com.jobSifarish.user.dto.ForgotPasswordSendOtpRequest;
import com.jobSifarish.user.dto.ForgotPasswordVerifyOtpRequest;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.service.PasswordService;
import com.jobSifarish.util.CommonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordServiceImpl implements PasswordService {

    private final UserDAO userDAO;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final UserAuthContext userAuthContext;

    private static final long OTP_VALIDITY_DURATION_MS = TimeUnit.MINUTES.toMillis(10); // 10 minutes
    private static final long OTP_COOLDOWN_DURATION_MS = TimeUnit.SECONDS.toMillis(120); // 2 minutes cooldown

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> sendForgotPasswordOtp(ForgotPasswordSendOtpRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase();
        UserDO userDO = userDAO.findByEmailAddress(email);

        if (userDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "No account registered with this email address."));
        }

        // 120s Cooldown Check
        Long otpExpireTime = userDO.getOtpExpireTime();
        if (otpExpireTime != null && otpExpireTime > 0) {
            long otpGeneratedAt = otpExpireTime - OTP_VALIDITY_DURATION_MS;
            long elapsedSinceLastOtp = System.currentTimeMillis() - otpGeneratedAt;
            if (elapsedSinceLastOtp < OTP_COOLDOWN_DURATION_MS) {
                long waitSeconds = (OTP_COOLDOWN_DURATION_MS - elapsedSinceLastOtp) / 1000;
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(ApiResponse.error("TOO_MANY_REQUESTS",
                                "Please wait " + waitSeconds + " second(s) before requesting another OTP."));
            }
        }

        int otp = CommonUtils.generateOTP();
        long newExpireTime = System.currentTimeMillis() + OTP_VALIDITY_DURATION_MS;

        userDO.setOtp(otp);
        userDO.setOtpExpireTime(newExpireTime);
        userDAO.save(userDO);

        emailService.sendForgotPasswordOtpEmail(email, userDO.getFullName(), otp);
        log.info("Forgot password OTP generated and dispatched to {}", email);

        return ResponseEntity.ok(ApiResponse.messageOnly("Password reset OTP has been sent to your registered email."));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Void>> verifyForgotPasswordOtp(ForgotPasswordVerifyOtpRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase();
        UserDO userDO = userDAO.findByEmailAddress(email);

        if (userDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "No account registered with this email address."));
        }

        Long otpExpireTime = userDO.getOtpExpireTime();
        if (otpExpireTime == null || System.currentTimeMillis() > otpExpireTime) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("OTP_EXPIRED", "The OTP has expired. Please request a new one."));
        }

        if (userDO.getOtp() != request.getOtp()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("INVALID_OTP", "The OTP entered is incorrect."));
        }

        return ResponseEntity.ok(ApiResponse.messageOnly("OTP verified successfully."));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> resetForgotPassword(ForgotPasswordResetRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase();
        UserDO userDO = userDAO.findByEmailAddress(email);

        if (userDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "No account registered with this email address."));
        }

        Long otpExpireTime = userDO.getOtpExpireTime();
        if (otpExpireTime == null || System.currentTimeMillis() > otpExpireTime) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("OTP_EXPIRED", "The OTP has expired. Please request a new one."));
        }

        if (userDO.getOtp() != request.getOtp()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("INVALID_OTP", "The OTP entered is incorrect."));
        }

        // Update password and clear OTP
        userDO.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userDO.setOtp(0);
        userDO.setOtpExpireTime(0L);
        userDAO.save(userDO);

        emailService.sendPasswordChangedConfirmationEmail(email, userDO.getFullName());
        log.info("Password successfully reset for user {}", email);

        return ResponseEntity.ok(ApiResponse.messageOnly("Password has been reset successfully. Please log in with your new password."));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> sendChangePasswordOtp() {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        String email = userDO.getEmailAddress();

        int otp = CommonUtils.generateOTP();
        long newExpireTime = System.currentTimeMillis() + OTP_VALIDITY_DURATION_MS;

        userDO.setOtp(otp);
        userDO.setOtpExpireTime(newExpireTime);
        userDAO.save(userDO);

        emailService.sendChangePasswordOtpEmail(email, userDO.getFullName(), otp);
        log.info("Change password OTP dispatched to authenticated user {}", email);

        return ResponseEntity.ok(ApiResponse.messageOnly("Verification OTP for password change has been sent to your email."));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> changePassword(ChangePasswordRequest requestBody) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        String email = userDO.getEmailAddress();

        if (!passwordEncoder.matches(requestBody.getOldPassword(), userDO.getPassword())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Current password does not match."));
        }

        Long otpExpireTime = userDO.getOtpExpireTime();
        if (otpExpireTime == null || System.currentTimeMillis() > otpExpireTime) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("OTP_EXPIRED", "The OTP has expired. Please request a new one."));
        }

        if (userDO.getOtp() != requestBody.getOtp()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("INVALID_OTP", "The OTP entered is incorrect."));
        }

        userDO.setPassword(passwordEncoder.encode(requestBody.getNewPassword()));
        userDO.setOtp(0);
        userDO.setOtpExpireTime(0L);
        userDAO.save(userDO);

        emailService.sendPasswordChangedConfirmationEmail(email, userDO.getFullName());
        log.info("Password successfully changed for authenticated user {}", email);

        return ResponseEntity.ok(ApiResponse.messageOnly("Password changed successfully."));
    }

    @Override
    public ResponseEntity<String> forgotChangePassword(ChangePassword requestBody) throws Exception {
        ForgotPasswordResetRequest resetRequest = ForgotPasswordResetRequest.builder()
                .emailAddress(requestBody.getEmailAddress())
                .otp(requestBody.getOtp())
                .newPassword(requestBody.getPassword())
                .build();
        ResponseEntity<ApiResponse<Void>> response = resetForgotPassword(resetRequest);

        JSONObject json = new JSONObject();
        if (response.getStatusCode().is2xxSuccessful()) {
            json.put(Constants.STATUS, HttpStatus.OK.value());
            json.put(Constants.MESSAGE, "Password Change Successfully");
            return ResponseEntity.ok(json.toString());
        } else {
            json.put(Constants.STATUS, response.getStatusCode().value());
            json.put(Constants.E_MESSAGE, response.getBody() != null ? response.getBody().getMessage() : "Error");
            return new ResponseEntity<>(json.toString(), response.getStatusCode());
        }
    }
}
