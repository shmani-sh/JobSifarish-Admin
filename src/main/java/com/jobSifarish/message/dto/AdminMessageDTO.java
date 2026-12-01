package com.jobSifarish.message.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminMessageDTO {
    private String messageId;
    private String conversationId;
    private String senderId;
    private String senderName;
    private String senderEmail;
    private String receiverId;
    private String receiverName;
    private String receiverEmail;
    private String message;
    private String messageType;
    private Long sentTime;
    private boolean read;
    private boolean deleted;
    private boolean deletedBySender;
    private boolean deletedByReceiver;

    public static AdminMessageDTO from(MessageDO m) {
        UserDO s = m.getSenderUserDO();
        UserDO r = m.getRecievedUserDO();
        return AdminMessageDTO.builder()
                .messageId(HashIdUtil.encode(m.getMessageId()))
                .conversationId(m.getChatRoomId())
                .senderId(s != null ? HashIdUtil.encode(s.getUserId()) : null)
                .senderName(s != null ? s.getFullName() : null)
                .senderEmail(s != null ? s.getEmailAddress() : null)
                .receiverId(r != null ? HashIdUtil.encode(r.getUserId()) : null)
                .receiverName(r != null ? r.getFullName() : null)
                .receiverEmail(r != null ? r.getEmailAddress() : null)
                .message(m.getMessage())
                .messageType(m.getmType())
                .sentTime(m.getSendTime())
                .read(m.isMessageRead())
                .deleted(m.isDeleted())
                .deletedBySender(m.isSenderDeleted())
                .deletedByReceiver(m.isRecieverDeleted())
                .build();
    }
}
