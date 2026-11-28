package com.jobSifarish.user.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserBaseProfileDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long rawUserId;
    private String userId; // 36-char masked
    private String fullName;
    private String jobProfileName;
    private String profileImageUrl;
    private String coverImageUrl;
    private String city;
    private String state;
    private String country;
    private String gender;
    private Long dob;
    private String aboutMe;
    private String language;
    private String userStatus;

    // Social Links
    private String linkedinUrl;
    private String githubUrl;
    private String portfolioUrl;
    private String twitterUrl;

    // Mentor & Session Details
    private ProfileSessionDTO sessionDetails;
    private Double mentorRating;
    private Double rating;
    private Integer totalCompletedSessions;

    // Collections
    @Builder.Default
    private List<SkillDTO> skills = Collections.emptyList();

    @Builder.Default
    private List<EducationDTO> education = Collections.emptyList();

    @Builder.Default
    private List<ExperienceDTO> experiences = Collections.emptyList();

    @Builder.Default
    private List<AchievementDTO> achievements = Collections.emptyList();
}
