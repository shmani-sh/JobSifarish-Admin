package com.jobSifarish.payment.entity;

import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "cancellation_strike_logs", indexes = {
        @Index(name = "idx_csl_user_time", columnList = "user_id, created_at"),
        @Index(name = "idx_csl_session", columnList = "session_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancellationStrikeLogDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserDO user;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "actor_role", nullable = false, length = 30)
    private String actorRole;

    @Column(name = "strike_reason", nullable = false, length = 100)
    private String strikeReason;

    @Builder.Default
    @Column(name = "strike_weight", nullable = false)
    private Integer strikeWeight = 1;

    @Column(name = "penalty_amount")
    private Double penaltyAmount;

    @Column(name = "action_taken", length = 200)
    private String actionTaken;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;
}
