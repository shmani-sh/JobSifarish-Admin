package com.jobSifarish.message.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.session.dto.SessionCardDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MessageDTO {
    private String messageId;
    private String conversationId;
    private String chatRoomId;
    private String senderUserId;
    private String recipientUserId;
    private String senderFullName;
    private String message;
    private String messageType;
    private Long sendTime;
    private Boolean isRead;
    private Boolean isDeleted;
    private Boolean isSelf;
    private MessageReplyDTO replyTo;
    private SessionCardDTO sessionCard;
}
