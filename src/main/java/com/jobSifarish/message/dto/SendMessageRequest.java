package com.jobSifarish.message.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendMessageRequest {

    @JsonAlias({"recipientId", "receiverUserId", "receiverId"})
    private String recipientUserId;

    @NotBlank(message = "Message content cannot be blank")
    private String message;

    @Builder.Default
    private String messageType = "TEXT";

    /**
     * Optional hashed ID of the message being replied to (WhatsApp-style reply quote)
     */
    private String replyToMessageId;

    private String clientMessageId;
}
