package com.jobSifarish.message.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DirectConversationResponse {
    private String conversationId;
    private String type;
    private String otherUserId;
    private String participantUserId;
    private String fullName;
    private String emailAddress;
    private String profileImageUrl;
    private String jobProfileName;
    private Long createdAt;
}
