package com.jobSifarish.payment.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * A one-time code staff send to a mentor to confirm a new payout account over the phone. Only a hash of the
 * code is stored. Admin-owned table, created by Flyway (V8).
 */
@Entity
@Table(name = "payout_account_otps", indexes = {
        @Index(name = "idx_pao_mentor_created", columnList = "mentor_user_id, created_at"),
        @Index(name = "idx_pao_account", columnList = "account_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayoutAccountOtpDO {

    public static final String ACTIVE = "ACTIVE";       // can be entered
    public static final String VERIFIED = "VERIFIED";   // entered correctly, account activated
    public static final String EXPIRED = "EXPIRED";     // time ran out
    public static final String LOCKED = "LOCKED";       // too many wrong tries
    public static final String REPLACED = "REPLACED";   // a newer code was sent, or the account changed

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "mentor_user_id", nullable = false)
    private Long mentorUserId;

    @Column(name = "code_hash", nullable = false, length = 100)
    private String codeHash;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "comment", length = 500)
    private String comment;

    @Column(name = "sent_by_admin_id")
    private Long sentByAdminId;

    @Column(name = "sent_by_email", length = 255)
    private String sentByEmail;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "expires_at", nullable = false)
    private Long expiresAt;

    @Column(name = "closed_at")
    private Long closedAt;

    @Column(name = "verified_by_email", length = 255)
    private String verifiedByEmail;
}
