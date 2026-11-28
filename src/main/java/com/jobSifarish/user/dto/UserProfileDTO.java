package com.jobSifarish.user.dto;

import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import lombok.*;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileDTO {

    private String userId; // 36-character encoded public ID
    private String fullName;
    private String emailAddress;
    private String mobileNumber;
    private String jobProfileName;
    private String profileImageUrl;
    private String coverImageUrl;
    private String city;
    private String state;
    private String country;
    private String address;
    private String gender;
    private Long dob;
    private String aboutMe;
    private String language;
    private String userStatus;
    private Integer profileCompleteness; // Only present for own profile; null when viewing others

    private String linkedinUrl;
    private String githubUrl;
    private String portfolioUrl;
    private String twitterUrl;

    private ProfileSessionDTO sessionDetails;
    private ProfileConnectionsDTO connections;
    private ProfileRatingsDTO ratings;
    private ProfileJobsDTO jobs;

    // Mentor specific metrics
    private Integer totalCompletedSessions;
    private Double mentorRating;
    private Double rating;

    // Report details
    private ReportDetailsDTO reports; // Present if user reported this profile (on other's profile), or latest report on own profile
    private List<ReportDetailsDTO> reportsReceived; // Present on own profile if any reports exist

    @Builder.Default
    private List<SkillDTO> skills = Collections.emptyList();

    @Builder.Default
    private List<EducationDTO> education = Collections.emptyList();

    @Builder.Default
    private List<ExperienceDTO> experiences = Collections.emptyList();

    @Builder.Default
    private List<AchievementDTO> achievements = Collections.emptyList();

    public static UserProfileDTO fromEntity(UserDO userDO) {
        return fromEntity(userDO, null, null, null, null, null, true, null);
    }

    public static UserProfileDTO fromEntity(UserDO userDO, int connectionCount) {
        ProfileConnectionsDTO connectionsDTO = ProfileConnectionsDTO.builder()
                .totalConnections(connectionCount)
                .pendingRequestsCount(0)
                .status("SELF")
                .build();
        return fromEntity(userDO, connectionsDTO, null, null, null, null, true, null);
    }

    public static UserProfileDTO fromEntity(
            UserDO userDO,
            ProfileConnectionsDTO connectionsDTO,
            ProfileRatingsDTO ratingsDTO,
            ProfileJobsDTO jobsDTO) {
        return fromEntity(userDO, connectionsDTO, ratingsDTO, jobsDTO, null, null, true, null);
    }

    public static UserProfileDTO fromEntity(
            UserDO userDO,
            ProfileConnectionsDTO connectionsDTO,
            ProfileRatingsDTO ratingsDTO,
            ProfileJobsDTO jobsDTO,
            ReportDetailsDTO reportsDTO,
            List<ReportDetailsDTO> reportsReceivedList,
            boolean isOwnProfile) {
        return fromEntity(userDO, connectionsDTO, ratingsDTO, jobsDTO, reportsDTO, reportsReceivedList, isOwnProfile, null);
    }

    public static UserProfileDTO fromEntity(
            UserDO userDO,
            ProfileConnectionsDTO connectionsDTO,
            ProfileRatingsDTO ratingsDTO,
            ProfileJobsDTO jobsDTO,
            ReportDetailsDTO reportsDTO,
            List<ReportDetailsDTO> reportsReceivedList,
            boolean isOwnProfile,
            Integer totalCompletedSessions) {

        if (userDO == null) {
            return null;
        }

        String profileUrl = userDO.getProfileImageUrl();
        try {
            if (profileUrl != null && !profileUrl.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(profileUrl);
                if (signed != null) {
                    profileUrl = signed;
                }
            }
        } catch (Exception ignored) {
        }

        String coverUrl = userDO.getCoverImageUrl();
        try {
            if (coverUrl != null && !coverUrl.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(coverUrl);
                if (signed != null) {
                    coverUrl = signed;
                }
            }
        } catch (Exception ignored) {
        }

        // Skills mapping
        List<SkillDTO> skillList = Collections.emptyList();
        if (userDO.getSkillSetDOs() != null && !userDO.getSkillSetDOs().isEmpty()) {
            skillList = userDO.getSkillSetDOs().stream()
                    .map(SkillDTO::fromEntity)
                    .toList();
        }

        // Education mapping
        List<EducationDTO> educationList = Collections.emptyList();
        if (userDO.getEducationDetailList() != null && !userDO.getEducationDetailList().isEmpty()) {
            educationList = userDO.getEducationDetailList().stream()
                    .map(EducationDTO::fromEntity)
                    .toList();
        }

        // Experience mapping
        List<ExperienceDTO> experienceList = Collections.emptyList();
        if (userDO.getProfessionalDOs() != null && !userDO.getProfessionalDOs().isEmpty()) {
            experienceList = userDO.getProfessionalDOs().stream()
                    .map(ExperienceDTO::fromEntity)
                    .toList();
        }

        // Achievements mapping
        List<AchievementDTO> achievementList = Collections.emptyList();
        if (userDO.getAchievementDOs() != null && !userDO.getAchievementDOs().isEmpty()) {
            achievementList = userDO.getAchievementDOs().stream()
                    .map(AchievementDTO::fromEntity)
                    .toList();
        }

        // Profile completeness is only calculated and shown for the user's OWN profile
        Integer completeness = isOwnProfile ? calculateCompleteness(userDO, skillList, educationList, experienceList, achievementList) : null;

        // Privacy rules: Hide emailAddress, mobileNumber, exact address if viewing another user's profile
        String email = isOwnProfile ? userDO.getEmailAddress() : null;
        String mobile = isOwnProfile ? userDO.getMobileNumber() : null;
        String address = isOwnProfile ? userDO.getAddress() : null;

        boolean isMentor = userDO.isMentorVerified() || userDO.isAvailableForSession() || (totalCompletedSessions != null && totalCompletedSessions > 0);
        Double ratingVal = isMentor ? userDO.getOverAllRating() : null;

        return UserProfileDTO.builder()
                .userId(HashIdUtil.encode(HashIdUtil.IdType.USER, userDO.getUserId()))
                .fullName(userDO.getFullName())
                .emailAddress(email)
                .mobileNumber(mobile)
                .jobProfileName(userDO.getJobProfileName())
                .profileImageUrl(profileUrl)
                .coverImageUrl(coverUrl)
                .city(userDO.getCity())
                .state(userDO.getState())
                .country(userDO.getCountry())
                .address(address)
                .gender(userDO.getGender())
                .dob(userDO.getDob())
                .aboutMe(userDO.getAboutMe())
                .language(userDO.getLanguage())
                .userStatus(userDO.getUserStatus() != null ? userDO.getUserStatus().name() : null)
                .profileCompleteness(completeness)
                .linkedinUrl(userDO.getLinkedinUrl())
                .githubUrl(userDO.getGithubUrl())
                .portfolioUrl(userDO.getPortfolioUrl())
                .twitterUrl(userDO.getTwitterUrl())
                .sessionDetails(ProfileSessionDTO.fromEntity(userDO, isMentor ? totalCompletedSessions : null))
                .connections(connectionsDTO)
                .ratings(ratingsDTO)
                .jobs(jobsDTO)
                .totalCompletedSessions(isMentor ? totalCompletedSessions : null)
                .mentorRating(ratingVal)
                .rating(ratingVal)
                .reports(reportsDTO)
                .reportsReceived(reportsReceivedList)
                .skills(skillList)
                .education(educationList)
                .experiences(experienceList)
                .achievements(achievementList)
                .build();
    }

    private static int calculateCompleteness(
            UserDO userDO,
            List<SkillDTO> skills,
            List<EducationDTO> education,
            List<ExperienceDTO> experiences,
            List<AchievementDTO> achievements) {

        int score = 0;

        // 1. Profile photo (+15%)
        if (userDO.getProfileImageUrl() != null && !userDO.getProfileImageUrl().isBlank()) {
            score += 15;
        }

        // 2. Cover / Banner photo (+5%)
        if (userDO.getCoverImageUrl() != null && !userDO.getCoverImageUrl().isBlank()) {
            score += 5;
        }

        // 3. Headline / Job Profile Name (+10%)
        if (userDO.getJobProfileName() != null && !userDO.getJobProfileName().isBlank()) {
            score += 10;
        }

        // 4. Location (+10%)
        if ((userDO.getCity() != null && !userDO.getCity().isBlank()) ||
            (userDO.getState() != null && !userDO.getState().isBlank()) ||
            (userDO.getCountry() != null && !userDO.getCountry().isBlank())) {
            score += 10;
        }

        // 5. About Me / Bio (+10%)
        if (userDO.getAboutMe() != null && !userDO.getAboutMe().isBlank()) {
            score += 10;
        }

        // 6. Mobile Number (+10%)
        if (userDO.getMobileNumber() != null && !userDO.getMobileNumber().isBlank()) {
            score += 10;
        }

        // 7. Languages Known (+5%)
        if (userDO.getLanguage() != null && !userDO.getLanguage().isBlank()) {
            score += 5;
        }

        // 8. Skills (+15%: 1 skill = 5%, 2 skills = 10%, 3+ skills = 15%)
        if (skills != null && !skills.isEmpty()) {
            if (skills.size() >= 3) {
                score += 15;
            } else if (skills.size() == 2) {
                score += 10;
            } else {
                score += 5;
            }
        }

        // 9. Education - at least 1 entry (+10%)
        if (education != null && !education.isEmpty()) {
            score += 10;
        }

        // 10. Work Experience OR Projects (+10% - Fresher friendly!)
        boolean hasExperience = experiences != null && !experiences.isEmpty();
        boolean hasProjects = experiences != null && experiences.stream()
                .anyMatch(exp -> exp.getProjects() != null && !exp.getProjects().isEmpty());
        boolean hasAchievements = achievements != null && !achievements.isEmpty();

        if (hasExperience || hasProjects || hasAchievements) {
            score += 10;
        }

        return Math.min(score, 100);
    }
}
