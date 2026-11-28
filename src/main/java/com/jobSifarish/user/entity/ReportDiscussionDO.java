package com.jobSifarish.user.entity;

import jakarta.persistence.*;
import lombok.*;

@Table(name = "report_discussion")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"reportUserDO", "senderUserDO"})
public class ReportDiscussionDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long discussionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_user_id", nullable = false)
    private ReportUserDO reportUserDO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_user_id", nullable = false)
    private UserDO senderUserDO;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(nullable = false)
    private Long sentTime;
}
