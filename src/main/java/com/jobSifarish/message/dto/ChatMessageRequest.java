package com.jobSifarish.message.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageRequest {

    /**
     * Target recipient's hashed ID or userId (preferred over email)
     */
    @JsonAlias({"receiverUserId", "recipientUserId", "receiverId"})
    private String recipientId;

    private String message;
    private String chatRoomId;
    private String replyToMessageId;
}
