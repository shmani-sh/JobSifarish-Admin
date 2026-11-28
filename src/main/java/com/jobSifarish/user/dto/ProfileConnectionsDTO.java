package com.jobSifarish.user.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileConnectionsDTO {
    private int totalConnections;
    private Integer pendingRequestsCount; // Present on own profile, null on other user profile
    private String status; // "NOT_CONNECTED", "REQUEST_SENT", "REQUEST_RECEIVED", "CONNECTED", "SELF"
}
