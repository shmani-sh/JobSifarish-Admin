package com.jobSifarish.user.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "password")
public class LoginRequest {

    @NotBlank(message = "Email address cannot be empty")
    @Email(message = "Please provide a valid email address")
    @JsonAlias({"email", "emailAddress", "username"})
    private String emailAddress;

    @NotBlank(message = "Password cannot be empty")
    private String password;

    public void setEmailAddress(String emailAddress) {
        this.emailAddress = emailAddress == null ? null : emailAddress.trim();
    }
}
