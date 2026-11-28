package com.jobSifarish.user.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.jobSifarish.enums.Role;
import com.jobSifarish.enums.UserStatus;
import com.jobSifarish.enums.converter.RoleConverter;
import com.jobSifarish.job.entity.ApplyJobDO;
import com.jobSifarish.job.entity.JobBookmarkDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.job.entity.JobReportDO;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.payment.entity.PaymentReceiverDO;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.ColumnDefault;

import java.util.List;

@Entity
@Table
@Getter
@Setter
@AllArgsConstructor
@Builder
@ToString(onlyExplicitlyIncluded = true)
public class UserDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ToString.Include
    private Long userId;

    @Column(unique = true, length = 3000, nullable = false)
    @ToString.Include
    private String emailAddress;

    @Column(name = "google_id", length = 100)
    private String googleId;

    @ToString.Include
    private String fullName;

    @ToString.Include
    @Column(name = "mobile_number", unique = true)
    private String mobileNumber;

    private String password;
    private String oldPassword;

    @Transient
    private String confirmPassword;

    private String gender;
    private Long dob;
    private String address;
    private String city;
    private String state;
    private String country;

    private int otp;
    private Long otpExpireTime;

    @Column(length = 1000)
    private String profileImageUrl;

    @Column(length = 1000)
    private String coverImageUrl;

    @Column(length = 3000)
    private String aboutMe;

    @Column(length = 1000)
    private String language;

    private boolean isEmailVerified;
    private String jobProfileName;

    @OneToMany(mappedBy = "userDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("sessionStart desc")
    @BatchSize(size = 20)
    private List<EducationDetailDO> educationDetailList;

    @OneToMany(mappedBy = "userDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("postDate desc")
    @BatchSize(size = 20)
    private List<JobDO> jobDOList;

    @OneToMany(mappedBy = "userDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("joinedFrom desc")
    @BatchSize(size = 20)
    private List<ProfessionalDO> professionalDOs;

    @JsonIgnore
    @OneToMany(mappedBy = "userDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<UserFriendListDO> userFriendListDOs;

    @JsonIgnore
    @OneToMany(mappedBy = "jobAppliedBy", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<ApplyJobDO> jobAppliedBy;

    @OneToMany(mappedBy = "userDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @BatchSize(size = 20)
    private List<SkillSetDO> skillSetDOs;

    @OneToMany(mappedBy = "userDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @BatchSize(size = 20)
    private List<AchievementDO> achievementDOs;

    @Convert(converter = RoleConverter.class)
    @Column(name = "user_role", nullable = false)
    @Builder.Default
    @ToString.Include
    private Role userRole = Role.USER;

    @OneToMany(mappedBy = "ratedForUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("createdTime desc")
    private List<UserRatingDO> ratedForUserDOList;

    @OneToMany(mappedBy = "ratedByUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("createdTime desc")
    private List<UserRatingDO> ratedByUserDOList;

    @OneToMany(mappedBy = "reportedByUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<ReportUserDO> reportedByUserDOList;

    @OneToMany(mappedBy = "reportedToUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<ReportUserDO> reportedTOUserDO;

    @OneToOne(mappedBy = "requestedUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private RequestedUserForLiveSessionApprovalDO sessionApprovalDO;

    private double overAllRating;

    @Column(nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private boolean availableForSession = false;

    @Column(nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private boolean mentorVerified = false;

    private Double sessionRatePerMinute;
    private Double sessionDiscountPercentage;

    @Column(name = "custom_commission_percentage")
    private Double customCommissionPercentage;

    private boolean isUserBlocked;

    @Column(nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private boolean isDeleted = false;

    private Long deletedAt;

    @Column(length = 500)
    private String linkedinUrl;

    @Column(length = 500)
    private String githubUrl;

    @Column(length = 500)
    private String portfolioUrl;

    @Column(length = 500)
    private String twitterUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    @ToString.Include
    private UserStatus userStatus = UserStatus.OFFLINE;

    @OneToMany(mappedBy = "jobReportedBy", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<JobReportDO> jobReportDOList;

    @OneToMany(mappedBy = "jobBookmarkBy", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<JobBookmarkDO> jobBookmarkDOList;

    @OneToMany(mappedBy = "paymentByUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<PaymentDO> paymentDOByList;

    @OneToMany(mappedBy = "paymentReceivedUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<PaymentDO> paymentDOTOList;

    @OneToMany(mappedBy = "paymentTOUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<PaymentReceiverDO> paymentReceiverDOList;

    @OneToMany(mappedBy = "paymentByUserDO", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<PaymentReceiverDO> paymentByDOList;

    public UserDO() {
        this.userStatus = UserStatus.OFFLINE;
        this.userRole = Role.USER;
        this.isDeleted = false;
    }

    public List<JobDO> getJobDOList() {
        return jobDOList;
    }

    public void setJobDOList(List<JobDO> jobDOList) {
        this.jobDOList = jobDOList;
    }

    public Role getUserRole() {
        return userRole != null ? userRole : Role.USER;
    }

    public void setUserRole(Role userRole) {
        this.userRole = userRole != null ? userRole : Role.USER;
    }

    public void setUserRole(String roleStr) {
        this.userRole = Role.fromString(roleStr);
    }

    // Backward-compatibility alias for mentor verification
    public boolean isVerifiedFromForLiveSession() {
        return mentorVerified;
    }

    public void setVerifiedFromForLiveSession(boolean verifiedFromForLiveSession) {
        this.mentorVerified = verifiedFromForLiveSession;
    }
}
