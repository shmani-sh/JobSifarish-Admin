package com.jobSifarish.admin.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Education history for internal admin employees in {@code admin_education_details}.
 */
@Entity
@Table(name = "admin_education_details")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminEducationDetailModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "education_id")
    private Long educationId;

    @Column(name = "education_type", length = 100)
    private String educationType;

    @Column(name = "school_name", length = 255)
    private String schoolName;

    @Column(name = "scored_marks", length = 50)
    private String scoredMarks;

    @Column(name = "total_marks", length = 50)
    private String totalMarks;

    @Column(name = "board_name", length = 255)
    private String boardName;

    @Column(name = "location", length = 255)
    private String location;

    @Column(name = "education_type_stream", length = 255)
    private String educationTypeStream;

    @Column(name = "session_start")
    private Long sessionStart;

    @Column(name = "session_end")
    private Long sessionEnd;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_id", nullable = false)
    private AdminUserModel adminUser;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Long createdAt = System.currentTimeMillis();

    @Column(name = "updated_at")
    private Long updatedAt;
}
