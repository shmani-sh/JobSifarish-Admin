package com.jobSifarish.job.entity;

import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.user.entity.SkillSetDO;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLRestriction;

import java.util.List;

/**
 * Domain entity representing a Job Posting / Sifarish Referral Opening.
 */
@Entity
@Table(name = "jobdo", indexes = {
        @Index(name = "idx_job_status_postdate", columnList = "status, postDate"),
        @Index(name = "idx_job_location", columnList = "location"),
        @Index(name = "idx_job_company", columnList = "companyName")
})
@SQLRestriction("status != 'DELETED'")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"userDO", "applyJobDOList", "reportDOList", "bookmarkDOList", "jobType", "skillSetDOs"})
public class JobDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long jobId;

    private String jobTitle;

    @Column(columnDefinition = "TEXT")
    private String roleAndResponsibility;

    private String companyName;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String location;

    private Long postDate;

    private String joiningType;

    private String workplaceType; // "REMOTE", "HYBRID", "ON_SITE"

    private String offerPackage;

    @Builder.Default
    @Column(length = 10)
    private String currency = "INR";

    private Double expRequired; // Minimum experience

    private Double maxExp; // Maximum experience cap

    private String jobStreams;

    private String internalJobId; // Requisition ID in internal HR system

    private Long deadline; // Application deadline

    @Builder.Default
    @Column(nullable = false)
    private Long viewsCount = 0L;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private JobStatus status = JobStatus.ACTIVE;

    @Column(length = 500)
    private String remarks;

    private Long createdAt;

    private Long updatedAt;

    @OneToMany(mappedBy = "jobDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<JobTypeDO> jobType;

    @OneToMany(mappedBy = "jobDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<SkillSetDO> skillSetDOs;

    @ManyToOne(fetch = FetchType.LAZY)
    private UserDO userDO;

    @OneToMany(mappedBy = "jobDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<ApplyJobDO> applyJobDOList;

    @OneToMany(mappedBy = "jobDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<JobReportDO> reportDOList;

    @OneToMany(mappedBy = "jobDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<JobBookmarkDO> bookmarkDOList;

    @PrePersist
    protected void onCreate() {
        long now = System.currentTimeMillis();
        if (this.createdAt == null || this.createdAt == 0) this.createdAt = now;
        if (this.postDate == null || this.postDate == 0) this.postDate = now;
        this.updatedAt = now;
        if (this.status == null) this.status = JobStatus.ACTIVE;
        if (this.viewsCount == null) this.viewsCount = 0L;
        if (this.currency == null || this.currency.trim().isEmpty()) this.currency = "INR";
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = System.currentTimeMillis();
    }
}
