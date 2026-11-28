package com.jobSifarish.message.entity;

import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "message_deletions", indexes = {
        @Index(name = "idx_md_user_msg", columnList = "user_id, message_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageDeletionDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false)
    private Long messageId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserDO user;

    @Column(name = "deleted_at", nullable = false)
    private Long deletedAt;
}
