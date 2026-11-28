package com.jobSifarish.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(
    name = "user_suggestion_dismissed",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_user_dismissed", columnNames = {"user_id", "dismissed_user_id"})
    },
    indexes = {
        @Index(name = "idx_user_dismissed_uid", columnList = "user_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class UserSuggestionDismissedDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "dismissed_user_id", nullable = false)
    private Long dismissedUserId;

    @Column(name = "dismissed_at", nullable = false)
    private Long dismissedAt;
}
