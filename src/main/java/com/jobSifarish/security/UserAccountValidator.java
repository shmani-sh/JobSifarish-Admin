package com.jobSifarish.security;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.exception.AccountBlockedException;
import com.jobSifarish.exception.AccountNotVerifiedException;
import com.jobSifarish.exception.ResourceNotFoundException;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.stereotype.Component;

@Component
public class UserAccountValidator {

    public void validateAccountStatus(UserDO user) {
        if (user == null) {
            throw new ResourceNotFoundException("User account not found");
        }
        if (!user.isEmailVerified()) {
            throw new AccountNotVerifiedException("Your email is not verified. Please verify your OTP to activate your account.");
        }
        if (user.isUserBlocked()) {
            throw new AccountBlockedException("Your account has been suspended or blocked. Please contact support.");
        }
        if (user.isDeleted()) {
            throw new AccountBlockedException("Your account has been deleted or deactivated. Please contact support.");
        }
    }

    public void validateAdminStatus(AdminUserModel admin) {
        if (admin == null) {
            throw new ResourceNotFoundException("Administrator account not found");
        }
        if (!admin.isActive()) {
            throw new AccountNotVerifiedException("Administrator account is inactive. Please contact a system administrator.");
        }
        if (admin.isUserBlocked()) {
            throw new AccountBlockedException("Administrator account has been suspended or blocked.");
        }
        if (admin.isDeleted()) {
            throw new AccountBlockedException("Administrator account has been deactivated.");
        }
    }
}
