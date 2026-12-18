package com.jobSifarish.analytics;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * Minutes a user spent on the site on one day (Indian time). Written by the user backend (the website sends a
 * signal every minute while a page is open and visible); read-only here. Column types must match
 * com.jobSifarish.user.activity.UserDailyActivityDO in the user backend.
 */
@Entity
@Table(name = "user_daily_activity",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_daily_activity_user_date", columnNames = {"user_id", "activity_date"}),
        indexes = @Index(name = "idx_user_daily_activity_date", columnList = "activity_date"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDailyActivityDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(name = "active_minutes", nullable = false)
    private int activeMinutes;

    @Column(name = "first_seen_at")
    private Long firstSeenAt;

    @Column(name = "last_seen_at")
    private Long lastSeenAt;
}
