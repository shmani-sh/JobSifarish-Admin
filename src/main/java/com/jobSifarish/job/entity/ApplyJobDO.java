package com.jobSifarish.job.entity;

import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.user.entity.UserDO;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.NotFound;
import org.hibernate.annotations.NotFoundAction;

@Table
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"jobDO", "jobAppliedBy"})
public class ApplyJobDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String resumePath;

    @Column(length = 3000, nullable = false)
    private String messageString;

    @Column(length = 2000)
    private String recruiterNotes;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private ApplicationStage stage = ApplicationStage.APPLIED;

    private Long appliedDate;
    private Long updatedAt;

    @ManyToOne
    private UserDO jobAppliedBy;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "job_id")
    @NotFound(action = NotFoundAction.IGNORE)
    private JobDO jobDO;

    private boolean status;

    public ApplicationStage getStage() {
        return stage != null ? stage : ApplicationStage.APPLIED;
    }
}
