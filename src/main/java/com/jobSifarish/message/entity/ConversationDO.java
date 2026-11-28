package com.jobSifarish.message.entity;

import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "conversations", indexes = {
        @Index(name = "idx_conv_type_participants", columnList = "type, participant_one_id, participant_two_id"),
        @Index(name = "idx_conv_updated_at", columnList = "updated_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationDO {

    @Id
    @Column(name = "conversation_id", length = 64)
    private String conversationId; // e.g. "conv_1_2"

    @Column(name = "type", nullable = false, length = 16)
    @Builder.Default
    private String type = "DIRECT";

    @Column(name = "participant_one_id")
    private Long participantOneId;

    @Column(name = "participant_two_id")
    private Long participantTwoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private UserDO createdByUser;

    @Column(name = "last_message", length = 500)
    private String lastMessage;

    @Column(name = "last_message_time")
    private Long lastMessageTime;

    @Column(name = "last_sender_id")
    private Long lastSenderId;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at", nullable = false)
    private Long updatedAt;

    // Backward-compatibility aliases for legacy directUserLow / directUserHigh references
    public Long getDirectUserLow() {
        return participantOneId;
    }

    public void setDirectUserLow(Long val) {
        this.participantOneId = val;
    }

    public Long getDirectUserHigh() {
        return participantTwoId;
    }

    public void setDirectUserHigh(Long val) {
        this.participantTwoId = val;
    }
}
