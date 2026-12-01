package com.jobSifarish.job.entity;

import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.NotFound;
import org.hibernate.annotations.NotFoundAction;

@Entity
@Table(name = "job_reportdo")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobReportDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long jobReportId;

    private Long reportedTime;

    @Column(length = 500)
    private String comments;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO jobReportedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    @NotFound(action = NotFoundAction.IGNORE)
    private JobDO jobDO;

    // --- Moderation (columns added by Flyway V1; the user app keeps inserting with the 'ACTIVE' default) ---

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "ACTIVE"; // ACTIVE, DISMISSED, RESOLVED

    @Column(name = "resolution_action", length = 50)
    private String resolutionAction; // DISMISSED, RESOLVED, JOB_CLOSED, JOB_REMOVED

    @Column(name = "resolution_remarks", length = 2000)
    private String resolutionRemarks;

    @Column(name = "resolved_by")
    private String resolvedBy;

    @Column(name = "resolved_time")
    private Long resolvedTime;

    @PrePersist
    protected void onCreate() {
        if (this.reportedTime == null || this.reportedTime == 0) {
            this.reportedTime = System.currentTimeMillis();
        }
    }
}
