package com.jobSifarish.user.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.user.dto.GoogleLoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
import org.springframework.http.ResponseEntity;

public interface GoogleAuthService {

    /**
     * Generates Google OAuth2 consent URL for user login/signup.
     */
    ResponseEntity<ApiResponse<String>> getGoogleAuthorizeUrl(String redirectUri, String state);

    /**
     * Handles redirect callback from Google, exchanging authorization code, creating or loading user,
     * and redirecting to frontend with JWT credentials.
     */
    ResponseEntity<?> handleGoogleCallback(String code, String state, String redirectUri);

    /**
     * Direct endpoint to authenticate or register user via Google ID Token, Access Token, or Code.
     */
    ResponseEntity<ApiResponse<LoginResponse>> authenticateGoogleUser(GoogleLoginRequest request);
}
