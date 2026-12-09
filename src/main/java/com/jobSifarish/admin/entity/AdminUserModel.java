package com.jobSifarish.admin.entity;

import com.jobSifarish.admin.enums.AdminRole;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Internal platform employees ({@code ADMIN}, {@code FINANCE}, {@code OPERATIONS}, {@code SUPPORT}, {@code COMPLIANCE})
 * stored in {@code public.admin_user_model}.
 * Strictly contains official/HR employee attributes, education history, and prior professional history.
 * Platform customers ({@code USER}, {@code RECRUITER}) remain in {@code public.userdo}.
 */
@Entity
@Table(name = "admin_user_model")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(onlyExplicitlyIncluded = true)
public class AdminUserModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "admin_id")
    @ToString.Include
    private Long adminId;

    @Column(name = "employee_code", unique = true, length = 50)
    @ToString.Include
    private String employeeCode;

    @Column(name = "email_address", nullable = false, unique = true, length = 300)
    @ToString.Include
    private String emailAddress;

    @Column(name = "full_name", nullable = false, length = 255)
    @ToString.Include
    private String fullName;

    @Column(name = "mobile_number", unique = true, length = 30)
    private String mobileNumber;

    @Column(name = "password", nullable = false, length = 255)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    @Builder.Default
    @ToString.Include
    private AdminRole role = AdminRole.ADMIN;

    @Column(name = "department", length = 100)
    private String department;

    @Column(name = "designation", length = 150)
    private String designation;

    @Column(name = "employment_type", length = 50)
    private String employmentType;

    @Column(name = "employment_status", length = 50)
    @Builder.Default
    private String employmentStatus = "ACTIVE";

    @Column(name = "work_location", length = 150)
    private String workLocation;

    @Column(name = "joining_date")
    private Long joiningDate;

    @Column(name = "exit_date")
    private Long exitDate;

    @Column(name = "reporting_manager_id")
    private Long reportingManagerId;

    @Column(name = "emergency_contact_name", length = 150)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 30)
    private String emergencyContactPhone;

    @Column(name = "profile_image_url", length = 1000)
    private String profileImageUrl;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "is_user_blocked", nullable = false)
    @Builder.Default
    private boolean isUserBlocked = false;

    @Column(name = "is_deleted", nullable = false)
    @Builder.Default
    private boolean isDeleted = false;

    @Column(name = "deleted_at")
    private Long deletedAt;

    @Column(name = "token_version", nullable = false)
    @Builder.Default
    private long tokenVersion = 0L;

    @Column(name = "last_login_at")
    private Long lastLoginAt;

    @Column(name = "created_by_admin_id")
    private Long createdByAdminId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Long createdAt = System.currentTimeMillis();

    @Column(name = "updated_by_admin_id")
    private Long updatedByAdminId;

    @Column(name = "updated_at")
    private Long updatedAt;

    @OneToMany(mappedBy = "adminUser", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sessionStart desc")
    @Builder.Default
    private List<AdminEducationDetailModel> educationDetails = new ArrayList<>();

    @OneToMany(mappedBy = "adminUser", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("joinedFrom desc")
    @Builder.Default
    private List<AdminProfessionalDetailModel> professionalDetails = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = System.currentTimeMillis();
        }
        if (this.employmentStatus == null || this.employmentStatus.isBlank()) {
            this.employmentStatus = "ACTIVE";
        }
    }
}
