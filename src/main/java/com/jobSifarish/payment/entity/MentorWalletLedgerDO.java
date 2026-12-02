package com.jobSifarish.payment.entity;

import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "mentor_wallet_ledger", indexes = {
        @Index(name = "idx_mwl_mentor", columnList = "mentor_user_id"),
        @Index(name = "idx_mwl_session", columnList = "session_id"),
        @Index(name = "idx_mwl_settled", columnList = "settled")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MentorWalletLedgerDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_user_id", nullable = false)
    private UserDO mentor;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "payment_id")
    private Long paymentId;

    @Column(name = "entry_type", nullable = false, length = 50)
    private String entryType;

    @Column(name = "signed_amount", nullable = false)
    private Double signedAmount;

    @Column(name = "description", length = 500)
    private String description;

    @Builder.Default
    @Column(name = "settled", nullable = false)
    private boolean settled = false;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "settled_at")
    private Long settledAt;
}
