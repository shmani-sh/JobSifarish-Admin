package com.jobSifarish.session.entity;

import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "live_session_list", indexes = {
    @Index(name = "idx_ls_provider", columnList = "provider_user_id"),
    @Index(name = "idx_ls_learner", columnList = "learner_user_id"),
    @Index(name = "idx_ls_status", columnList = "status"),
    @Index(name = "idx_ls_start_time", columnList = "scheduled_start_time")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LiveSessionDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long sessionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_user_id", nullable = false)
    private UserDO provider;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "learner_user_id", nullable = false)
    private UserDO learner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private UserDO createdBy;

    @Column(nullable = false, length = 200)
    private String topic;

    @Column(length = 2000)
    private String agenda;

    @Column(name = "scheduled_start_time", nullable = false)
    private Long scheduledStartTime;

    @Column(name = "scheduled_end_time", nullable = false)
    private Long scheduledEndTime;

    @Column(name = "original_scheduled_start_time")
    private Long originalScheduledStartTime;

    @Builder.Default
    @Column(name = "reschedule_count")
    private Integer rescheduleCount = 0;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "rate_per_minute", nullable = false)
    private Double ratePerMinute;

    @Column(name = "discount_percentage")
    private Double discountPercentage;

    @Column(name = "total_amount", nullable = false)
    private Double totalAmount;

    @Builder.Default
    @Column(length = 10)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SessionStatus status;

    @Column(name = "meeting_url", length = 500)
    private String meetingUrl;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancelled_by_user_id")
    private Long cancelledByUserId;

    @Column(name = "cancelled_at")
    private Long cancelledAt;

    @Column(name = "effective_cancel_penalty_pct")
    private Double effectiveCancelPenaltyPct;

    @Column(name = "rescheduled_start_time")
    private Long rescheduledStartTime;

    @Column(name = "reschedule_reason", length = 500)
    private String rescheduleReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reschedule_requested_by_user_id")
    private UserDO rescheduleRequestedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "pre_reschedule_status", length = 30)
    private SessionStatus preRescheduleStatus;

    @Column(name = "razorpay_order_id")
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id")
    private String razorpayPaymentId;

    @Column(name = "payment_order_created_at")
    private Long paymentOrderCreatedAt;

    @Column(name = "mentor_joined_at")
    private Long mentorJoinedAt;

    @Column(name = "learner_joined_at")
    private Long learnerJoinedAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private PaymentDO payment;

    @Column(name = "rating_value")
    private Double ratingValue;

    @Column(name = "review_comment", length = 1000)
    private String reviewComment;

    @Column(name = "reviewed_at")
    private Long reviewedAt;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;
}
