package com.jobSifarish.util;

import com.jobSifarish.user.entity.UserDO;

/**
 * Utility class to validate password matching and constraints.
 */
public class PasswordValidator {

    private PasswordValidator() {
        // Private constructor for utility class
    }

    /**
     * Validates if the password and confirm password are provided and match.
     *
     * @param password        the primary password
     * @param confirmPassword the confirmation password
     * @throws IllegalArgumentException if validation fails
     */
    public static void validatePasswordMatch(String password, String confirmPassword) {
        if (password == null || password.trim().isEmpty()) {
            throw new IllegalArgumentException("Password cannot be empty");
        }

        if (confirmPassword == null || confirmPassword.trim().isEmpty()) {
            throw new IllegalArgumentException("Confirm password cannot be empty");
        }

        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Password and confirm password do not match");
        }
    }

    /**
     * Helper method to validate user registration password matching.
     *
     * @param userDO the user entity being registered
     * @throws IllegalArgumentException if passwords do not match or are invalid
     */
    public static void validateUserRegistrationPassword(UserDO userDO) {
        if (userDO == null) {
            throw new IllegalArgumentException("User details cannot be null");
        }
        validatePasswordMatch(userDO.getPassword(), userDO.getConfirmPassword());
    }
}
