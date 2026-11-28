package com.jobSifarish.security;

import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.exception.AccountBlockedException;
import com.jobSifarish.exception.AccountNotVerifiedException;
import com.jobSifarish.exception.ResourceNotFoundException;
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
}