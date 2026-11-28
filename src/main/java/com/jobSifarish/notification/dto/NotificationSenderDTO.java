package com.jobSifarish.notification.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationSenderDTO {

    @JsonProperty("userId")
    private String userId;

    @JsonProperty("numericUserId")
    private Long numericUserId;

    @JsonProperty("fullName")
    private String fullName;

    @JsonProperty("emailAddress")
    private String emailAddress;

    @JsonProperty("profileImageUrl")
    private String profileImageUrl;

    @JsonProperty("coverImageUrl")
    private String coverImageUrl;

    @JsonProperty("jobProfileName")
    private String jobProfileName;

    @JsonProperty("city")
    private String city;
}