package com.jobSifarish.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoogleLoginRequest {

    @Schema(description = "Google ID Token (JWT) from Google Identity Services SDK / One Tap", example = "eyJhbGciOiJSUzI1NiIs...")
    private String idToken;

    @Schema(description = "Google Access Token from OAuth2", example = "ya29.a0AfH6...")
    private String accessToken;

    @Schema(description = "Google Authorization Code from OAuth2 redirect flow", example = "4/0AeanS...")
    private String code;

    @Schema(description = "Optional redirect URI matching authorization request", example = "http://localhost:8082/api/user/auth/google/callback")
    private String redirectUri;
}
