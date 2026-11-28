package com.jobSifarish.message.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.util.HashIdUtil;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatMessageResponse {

    private String messageId;
    private String senderId;
    private String recipientId;
    private String message;
    private Long sendTime;
    private String chatRoomId;
    private String conversationId;
    private String sendByUserEmailId;
    private String recieverUserEmailId;

    public ChatMessageResponse(Long messageId, String message, String sendByUserEmailId,
                               String recieverUserEmailId, Long sendTime, String chatRoomId) {
        this.messageId = messageId != null ? HashIdUtil.encode(messageId) : null;
        this.message = message;
        this.sendByUserEmailId = sendByUserEmailId;
        this.recieverUserEmailId = recieverUserEmailId;
        this.sendTime = sendTime;
        this.chatRoomId = chatRoomId;
        this.conversationId = chatRoomId;
    }
}
