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
public class ConversationItemDTO {
    private String conversationId;
    private String type;
    private String title;
    private String avatarUrl;
    private String participantUserId;
    private String otherUserId;
    private String fullName;
    private String emailAddress;
    private String profileImageUrl;
    private String jobProfileName;
    private String lastMessage;
    private Long lastMessageTime;
    private String lastSenderId;
    private Integer unreadCount;
    private Boolean isArchived;
    private Boolean isMuted;
}
