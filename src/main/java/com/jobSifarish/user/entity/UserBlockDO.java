package com.jobSifarish.user.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user_block_list", indexes = {
        @Index(name = "idx_blocker_blocked", columnList = "blocker_user_id, blocked_user_id", unique = true),
        @Index(name = "idx_blocked_blocker", columnList = "blocked_user_id, blocker_user_id"),
        @Index(name = "idx_block_created_at", columnList = "createdAt")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"blocker", "blockedUser"})
public class UserBlockDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocker_user_id", nullable = false)
    private UserDO blocker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocked_user_id", nullable = false)
    private UserDO blockedUser;

    @Column(length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;
}
