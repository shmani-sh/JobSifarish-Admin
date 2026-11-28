package com.jobSifarish.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jobSifarish.shared.constant.Constants;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefreshTokenResponse {

    @JsonProperty(Constants.AUTHORIZATION_TOKEN)
    private String authorizationToken;

    private String refreshToken;
}
