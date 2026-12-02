package com.jobSifarish.payment.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "payment_audit_logs", indexes = {
        @Index(name = "idx_pal_payment", columnList = "payment_id"),
        @Index(name = "idx_pal_session", columnList = "session_id"),
        @Index(name = "idx_pal_order", columnList = "order_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentAuditLogDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payment_id")
    private Long paymentId;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "order_id", length = 100)
    private String orderId;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_role", length = 30)
    private String actorRole;

    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;

    @Column(name = "previous_status", length = 60)
    private String previousStatus;

    @Column(name = "new_status", length = 60)
    private String newStatus;

    @Column(name = "amount")
    private Double amount;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;
}
