package com.jobSifarish.message.entity;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.entity.PaymentReceiverDO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

/*
 * @author Manish (20/April/2021)
 * Modernized & optimized for One-to-One messaging and Live Sessions
 */

@Entity
@Table(name = "messagedo", indexes = {
        @Index(name = "idx_msg_chat_room_time", columnList = "chat_room_id, send_time"),
        @Index(name = "idx_msg_sender_receiver", columnList = "sender_userdo_user_id, recieved_userdo_user_id"),
        @Index(name = "idx_msg_unread", columnList = "recieved_userdo_user_id, is_message_read")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long messageId;

    /**
     * Mailbox Pattern backward-compatibility: The user who owns this specific copy.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO ownerUserDO;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO senderUserDO;

    @Column(length = 3000, nullable = false)
    private String message;

    private Long sendTime;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO recievedUserDO;

    /**
     * Delete for everyone / general soft delete flag.
     */
    @Builder.Default
    private boolean isDeleted = false;

    /**
     * Group ID linking sender & recipient copies if legacy mailbox rows exist.
     */
    private Long messageGroupId;

    @Builder.Default
    private boolean isSenderDeleted = false;

    @Builder.Default
    private boolean isRecieverDeleted = false;

    private String mType; // MESSAGE, MEETING, MEETING_CARD, SESSION_CARD
    private String meetingComment;
    private Long meetingScheduleEndTime;
    private String liveSessionMeetingUrl;
    private Long meetingScheduleStartTime;

    @Builder.Default
    private boolean isMessageRead = false;

    @Column(name = "chat_room_id", length = 64)
    private String chatRoomId;

    private String meetingRequestStatus;

    /**
     * Optional WhatsApp-style quote reply referencing an earlier message.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reply_to_message_id")
    private MessageDO replyToMessage;

    /**
     * Dedicated live session link when mType = 'SESSION_CARD' or 'MEETING_CARD'
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private LiveSessionDO liveSession;

    @OneToOne(mappedBy = "messageDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("paymentTime desc")
    private PaymentDO paymentDO;

    @OneToOne(mappedBy = "messageDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("paymentTime desc")
    private PaymentReceiverDO paymentReceiverDO;

    // Explicit backward-compatible getters and setters for mType
    public String getmType() {
        return mType;
    }

    public void setmType(String mType) {
        this.mType = mType;
    }
}
