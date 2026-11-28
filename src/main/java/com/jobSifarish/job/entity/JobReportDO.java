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

    @PrePersist
    protected void onCreate() {
        if (this.reportedTime == null || this.reportedTime == 0) {
            this.reportedTime = System.currentTimeMillis();
        }
    }
}
