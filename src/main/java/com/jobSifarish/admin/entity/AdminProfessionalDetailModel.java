package com.jobSifarish.admin.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Prior work/employment history for internal admin employees in {@code admin_professional_details}.
 */
@Entity
@Table(name = "admin_professional_details")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminProfessionalDetailModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "professional_id")
    private Long professionalId;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "designation", length = 255)
    private String designation;

    @Column(name = "joined_from")
    private Long joinedFrom;

    @Column(name = "to_date")
    private Long toDate;

    @Column(name = "joining_type", length = 100)
    private String joiningType;

    @Column(name = "location", length = 255)
    private String location;

    @Column(name = "description", length = 3000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_id", nullable = false)
    private AdminUserModel adminUser;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Long createdAt = System.currentTimeMillis();

    @Column(name = "updated_at")
    private Long updatedAt;
}
