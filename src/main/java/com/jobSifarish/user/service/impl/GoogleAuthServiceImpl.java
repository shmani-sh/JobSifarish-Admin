package com.jobSifarish.user.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.enums.Role;
import com.jobSifarish.enums.UserStatus;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dto.GoogleLoginRequest;
import com.jobSifarish.user.dto.LoginResponse;
import com.jobSifarish.user.dto.UserProfileDTO;
import com.jobSifarish.user.entity.RefreshTokenDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.service.GoogleAuthService;
import com.jobSifarish.user.service.RefreshTokenService;
import com.jobSifarish.util.JwtUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleAuthServiceImpl implements GoogleAuthService {

    private final UserDAO userDAO;
    private final JwtUtils jwtUtils;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final PlatformTransactionManager transactionManager;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${google.oauth.client-id:${google.calendar.client-id:}}")
    private String googleClientId;

    @Value("${google.oauth.client-secret:${google.calendar.client-secret:}}")
    private String googleClientSecret;

    @Value("${google.oauth.redirect-uri:http://localhost:8082/api/user/auth/google/callback}")
    private String defaultRedirectUri;

    @Override
    public ResponseEntity<ApiResponse<String>> getGoogleAuthorizeUrl(String redirectUri, String state) {
        if (googleClientId == null || googleClientId.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error(503, "Google OAuth is not configured. Please set google.calendar.client-id in application.properties"));
        }

        String targetRedirect = (redirectUri != null && !redirectUri.isBlank()) ? redirectUri.trim() : defaultRedirectUri;
        String stateParam = (state != null && !state.isBlank()) ? state.trim() : "/learner.html";

        String url = "https://accounts.google.com/o/oauth2/v2/auth?"
                + "client_id=" + URLEncoder.encode(googleClientId.trim(), StandardCharsets.UTF_8)
                + "&redirect_uri=" + URLEncoder.encode(targetRedirect, StandardCharsets.UTF_8)
                + "&response_type=code"
                + "&scope=" + URLEncoder.encode("openid email profile", StandardCharsets.UTF_8)
                + "&access_type=offline"
                + "&prompt=select_account"
                + "&state=" + URLEncoder.encode(stateParam, StandardCharsets.UTF_8);

        return ResponseEntity.ok(ApiResponse.success(200, "Google OAuth URL generated", url));
    }

    @Override
    public ResponseEntity<?> handleGoogleCallback(String code, String state, String redirectUri) {
        log.info("Handling Google OAuth redirect callback. state={}", state);
        try {
            String targetRedirect = (redirectUri != null && !redirectUri.isBlank()) ? redirectUri.trim() : defaultRedirectUri;

            // 1. Exchange code for Google Access & ID tokens
            HttpHeaders tokenHeaders = new HttpHeaders();
            tokenHeaders.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> tokenParams = new LinkedMultiValueMap<>();
            tokenParams.add("client_id", googleClientId.trim());
            tokenParams.add("client_secret", googleClientSecret.trim());
            tokenParams.add("code", code.trim());
            tokenParams.add("redirect_uri", targetRedirect);
            tokenParams.add("grant_type", "authorization_code");

            HttpEntity<MultiValueMap<String, String>> tokenReq = new HttpEntity<>(tokenParams, tokenHeaders);
            ResponseEntity<String> tokenRes = restTemplate.postForEntity("https://oauth2.googleapis.com/token", tokenReq, String.class);

            if (!tokenRes.getStatusCode().is2xxSuccessful() || tokenRes.getBody() == null) {
                return renderErrorBridge("Failed to exchange authorization code with Google.");
            }

            JSONObject tokenJson = new JSONObject(tokenRes.getBody());
            String accessToken = tokenJson.optString("access_token");
            String idToken = tokenJson.optString("id_token");

            // 2. Fetch User Profile from Google userinfo endpoint
            JSONObject userInfo = fetchGoogleUserInfo(accessToken, idToken);
            if (userInfo == null || !userInfo.has("email")) {
                return renderErrorBridge("Unable to retrieve email from Google profile.");
            }

            // 3. Process user login or auto-registration in dedicated isolated transaction
            LoginResponse loginResponse = processGoogleUser(userInfo);

            // 4. Determine destination URL
            String destination = (state != null && !state.isBlank()) ? state.trim() : "/learner.html";

            return renderSuccessBridge(loginResponse, destination);
        } catch (Exception e) {
            log.error("Google OAuth callback error: {}", e.getMessage(), e);
            return renderErrorBridge("Google Authentication Failed: " + e.getMessage());
        }
    }

    @Override
    public ResponseEntity<ApiResponse<LoginResponse>> authenticateGoogleUser(GoogleLoginRequest request) {
        if (request == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Request body cannot be null"));
        }

        try {
            JSONObject userInfo = null;

            if (request.getIdToken() != null && !request.getIdToken().isBlank()) {
                userInfo = fetchUserInfoFromIdToken(request.getIdToken().trim());
            } else if (request.getAccessToken() != null && !request.getAccessToken().isBlank()) {
                userInfo = fetchUserInfoFromAccessToken(request.getAccessToken().trim());
            } else if (request.getCode() != null && !request.getCode().isBlank()) {
                String targetRedirect = (request.getRedirectUri() != null && !request.getRedirectUri().isBlank())
                        ? request.getRedirectUri().trim() : defaultRedirectUri;

                HttpHeaders tokenHeaders = new HttpHeaders();
                tokenHeaders.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

                MultiValueMap<String, String> tokenParams = new LinkedMultiValueMap<>();
                tokenParams.add("client_id", googleClientId.trim());
                tokenParams.add("client_secret", googleClientSecret.trim());
                tokenParams.add("code", request.getCode().trim());
                tokenParams.add("redirect_uri", targetRedirect);
                tokenParams.add("grant_type", "authorization_code");

                HttpEntity<MultiValueMap<String, String>> tokenReq = new HttpEntity<>(tokenParams, tokenHeaders);
                ResponseEntity<String> tokenRes = restTemplate.postForEntity("https://oauth2.googleapis.com/token", tokenReq, String.class);
                if (tokenRes.getStatusCode().is2xxSuccessful() && tokenRes.getBody() != null) {
                    JSONObject tokenJson = new JSONObject(tokenRes.getBody());
                    userInfo = fetchGoogleUserInfo(tokenJson.optString("access_token"), tokenJson.optString("id_token"));
                }
            }

            if (userInfo == null || !userInfo.has("email")) {
                return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid or expired Google token"));
            }

            LoginResponse loginResponse = processGoogleUser(userInfo);
            return ResponseEntity.ok(ApiResponse.success(200, "Google Authentication Successful", loginResponse));
        } catch (Exception e) {
            log.error("Direct Google authentication error: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Google authentication failed: " + e.getMessage()));
        }
    }

    private JSONObject fetchGoogleUserInfo(String accessToken, String idToken) {
        // Try userinfo endpoint first using access_token
        if (accessToken != null && !accessToken.isBlank()) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setBearerAuth(accessToken.trim());
                HttpEntity<Void> req = new HttpEntity<>(headers);
                ResponseEntity<String> res = restTemplate.exchange("https://www.googleapis.com/oauth2/v3/userinfo", HttpMethod.GET, req, String.class);
                if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                    return new JSONObject(res.getBody());
                }
            } catch (Exception e) {
                log.warn("Failed to fetch userinfo with access_token: {}", e.getMessage());
            }
        }

        // Fallback to tokeninfo using id_token
        if (idToken != null && !idToken.isBlank()) {
            return fetchUserInfoFromIdToken(idToken);
        }

        return null;
    }

    private JSONObject fetchUserInfoFromAccessToken(String accessToken) {
        return fetchGoogleUserInfo(accessToken, null);
    }

    private JSONObject fetchUserInfoFromIdToken(String idToken) {
        try {
            ResponseEntity<String> res = restTemplate.getForEntity("https://oauth2.googleapis.com/tokeninfo?id_token=" + idToken, String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                return new JSONObject(res.getBody());
            }
        } catch (Exception e) {
            log.warn("Failed to fetch userinfo with id_token: {}", e.getMessage());
        }
        return null;
    }

    private LoginResponse processGoogleUser(JSONObject userInfo) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        return tx.execute(status -> {
            String email = userInfo.getString("email").trim().toLowerCase();
            String sub = userInfo.optString("sub");
            String name = userInfo.optString("name", "Google User");
            String picture = userInfo.optString("picture");

            UserDO user = userDAO.findByEmailAddress(email);

            if (user != null) {
                if (user.isUserBlocked()) {
                    throw new RuntimeException("Account for " + email + " is blocked. Please contact support.");
                }
                boolean updated = false;
                if (user.getGoogleId() == null || user.getGoogleId().isBlank()) {
                    user.setGoogleId(sub);
                    updated = true;
                }
                if (!user.isEmailVerified()) {
                    user.setEmailVerified(true);
                    updated = true;
                }
                if ((user.getProfileImageUrl() == null || user.getProfileImageUrl().isBlank()) && picture != null && !picture.isBlank()) {
                    user.setProfileImageUrl(picture);
                    updated = true;
                }
                if (updated) {
                    user = userDAO.save(user);
                }
                log.info("Google OAuth login successful for existing user: {}", email);
            } else {
                // Auto-signup new Learner (Role.USER)
                user = UserDO.builder()
                        .emailAddress(email)
                        .fullName(name.isBlank() ? "Google User" : name.trim())
                        .googleId(sub)
                        .profileImageUrl(picture)
                        .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                        .isEmailVerified(true)
                        .userRole(Role.USER)
                        .userStatus(UserStatus.ONLINE)
                        .mentorVerified(false)
                        .availableForSession(false)
                        .overAllRating(0.0)
                        .otp(0)
                        .isUserBlocked(false)
                        .build();

                user = userDAO.save(user);
                log.info("New user registered successfully via Google OAuth: email={}, role={}", email, user.getUserRole());
            }

            String jwt = jwtUtils.generateToken(user.getEmailAddress());
            RefreshTokenDO refreshToken = refreshTokenService.createRefreshToken(user);
            UserProfileDTO profileDTO = UserProfileDTO.fromEntity(user);

            return LoginResponse.builder()
                    .authorizationToken(jwt)
                    .refreshToken(refreshToken.getToken())
                    .user(profileDTO)
                    .build();
        });
    }

    private ResponseEntity<String> renderSuccessBridge(LoginResponse loginResponse, String destination) {
        JSONObject dataJson = new JSONObject();
        dataJson.put("authorizationToken", loginResponse.getAuthorizationToken());
        dataJson.put("refreshToken", loginResponse.getRefreshToken());
        if (loginResponse.getUser() != null) {
            JSONObject uJson = new JSONObject();
            uJson.put("userId", loginResponse.getUser().getUserId());
            uJson.put("fullName", loginResponse.getUser().getFullName());
            uJson.put("emailAddress", loginResponse.getUser().getEmailAddress());
            dataJson.put("user", uJson);
        }

        String html = "<!DOCTYPE html>\n"
                + "<html lang=\"en\">\n"
                + "<head>\n"
                + "  <meta charset=\"UTF-8\">\n"
                + "  <title>Google Sign-In Successful</title>\n"
                + "  <style>\n"
                + "    body { background: #0f172a; color: #f8fafc; font-family: system-ui, sans-serif; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; }\n"
                + "    .card { background: #1e293b; padding: 2rem; border-radius: 1rem; border: 1px solid #334155; text-align: center; max-width: 400px; box-shadow: 0 20px 25px -5px rgba(0,0,0,0.5); }\n"
                + "    .spinner { border: 3px solid rgba(255,255,255,0.1); border-top: 3px solid #10b981; border-radius: 50%; width: 32px; height: 32px; animation: spin 1s linear infinite; margin: 0 auto 1rem; }\n"
                + "    @keyframes spin { 0% { transform: rotate(0deg); } 100% { transform: rotate(360deg); } }\n"
                + "  </style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class=\"card\">\n"
                + "    <div class=\"spinner\"></div>\n"
                + "    <h2 style=\"color: #10b981; margin: 0 0 0.5rem;\">Login Successful!</h2>\n"
                + "    <p style=\"color: #94a3b8; font-size: 0.875rem; margin: 0;\">Authenticating with JobSifarish...</p>\n"
                + "  </div>\n"
                + "  <script>\n"
                + "    const authData = " + dataJson + ";\n"
                + "    if (window.opener) {\n"
                + "      window.opener.postMessage({ type: 'GOOGLE_AUTH_SUCCESS', data: authData }, '*');\n"
                + "      window.close();\n"
                + "    } else {\n"
                + "      if ('" + destination + "'.indexOf('mentor') !== -1) {\n"
                + "        localStorage.setItem('mentor_token', authData.authorizationToken);\n"
                + "        if (authData.user) localStorage.setItem('mentor_user', JSON.stringify(authData.user));\n"
                + "      } else {\n"
                + "        localStorage.setItem('learner_token', authData.authorizationToken);\n"
                + "        if (authData.user) localStorage.setItem('learner_user', JSON.stringify(authData.user));\n"
                + "      }\n"
                + "      window.location.href = '" + destination + "';\n"
                + "    }\n"
                + "  </script>\n"
                + "</body>\n"
                + "</html>";

        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }

    private ResponseEntity<String> renderErrorBridge(String errorMessage) {
        String html = "<!DOCTYPE html>\n"
                + "<html lang=\"en\">\n"
                + "<head>\n"
                + "  <meta charset=\"UTF-8\">\n"
                + "  <title>Google Sign-In Failed</title>\n"
                + "  <style>\n"
                + "    body { background: #0f172a; color: #f8fafc; font-family: system-ui, sans-serif; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; }\n"
                + "    .card { background: #1e293b; padding: 2rem; border-radius: 1rem; border: 1px solid #e11d48; text-align: center; max-width: 420px; }\n"
                + "    button { margin-top: 1rem; padding: 0.5rem 1rem; background: #e11d48; color: white; border: none; border-radius: 0.5rem; cursor: pointer; }\n"
                + "  </style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class=\"card\">\n"
                + "    <h2 style=\"color: #f43f5e;\">Authentication Failed</h2>\n"
                + "    <p style=\"color: #cbd5e1; font-size: 0.875rem;\">" + errorMessage + "</p>\n"
                + "    <button onclick=\"window.close()\">Close Window</button>\n"
                + "  </div>\n"
                + "</body>\n"
                + "</html>";

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }
}
