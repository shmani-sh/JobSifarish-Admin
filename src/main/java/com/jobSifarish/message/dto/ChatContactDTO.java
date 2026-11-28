package com.jobSifarish.message.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for contacts directory and chat search.
 * Distinguishes users who have chatted vs. users who are accepted connections but have never chatted yet.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatContactDTO {
    private String userId;
    private String fullName;
    private String emailAddress;
    private String profileImageUrl;
    private String jobProfileName;
    private String conversationId;
    private String chatStatus; // "CHATTED" or "NEVER_CHATTED"
    private String lastMessage;
    private Long lastMessageTime;
    private Integer unreadCount;
    private Boolean isConnection;
}
