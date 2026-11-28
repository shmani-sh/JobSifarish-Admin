package com.jobSifarish.user.service.impl;

import com.jobSifarish.configuration.RedisConfig;
import com.jobSifarish.exception.ResourceNotFoundException;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dto.*;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.service.UserCacheService;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

@Service
public class UserCacheServiceImpl implements UserCacheService {

    private static final Logger logger = LoggerFactory.getLogger(UserCacheServiceImpl.class);

    @Autowired
    private UserDAO userDAO;

    @Autowired(required = false)
    private LiveSessionDAO liveSessionDAO;

    @Override
    @Cacheable(value = RedisConfig.CACHE_USERS, key = "#rawUserId")
    @Transactional(readOnly = true)
    public UserBaseProfileDTO getCachedUserBase(Long rawUserId) {
        logger.info("Cache MISS for user rawUserId={}. Fetching from PostgreSQL...", rawUserId);

        UserDO userDO = userDAO.findByIdWithFullProfile(rawUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + HashIdUtil.encode(HashIdUtil.IdType.USER, rawUserId)));

        String publicUserId = HashIdUtil.encode(HashIdUtil.IdType.USER, userDO.getUserId());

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

        List<SkillDTO> skillList = Collections.emptyList();
        if (userDO.getSkillSetDOs() != null && !userDO.getSkillSetDOs().isEmpty()) {
            skillList = userDO.getSkillSetDOs().stream()
                    .map(SkillDTO::fromEntity)
                    .toList();
        }

        List<EducationDTO> educationList = Collections.emptyList();
        if (userDO.getEducationDetailList() != null && !userDO.getEducationDetailList().isEmpty()) {
            educationList = userDO.getEducationDetailList().stream()
                    .map(EducationDTO::fromEntity)
                    .toList();
        }

        List<ExperienceDTO> experienceList = Collections.emptyList();
        if (userDO.getProfessionalDOs() != null && !userDO.getProfessionalDOs().isEmpty()) {
            experienceList = userDO.getProfessionalDOs().stream()
                    .map(ExperienceDTO::fromEntity)
                    .toList();
        }

        List<AchievementDTO> achievementList = Collections.emptyList();
        if (userDO.getAchievementDOs() != null && !userDO.getAchievementDOs().isEmpty()) {
            achievementList = userDO.getAchievementDOs().stream()
                    .map(AchievementDTO::fromEntity)
                    .toList();
        }

        Integer completedSessionsCount = null;
        if (liveSessionDAO != null && (userDO.isMentorVerified() || userDO.isAvailableForSession())) {
            try {
                completedSessionsCount = (int) liveSessionDAO.countByProviderAndStatus(userDO, SessionStatus.COMPLETED);
            } catch (Exception ignored) {
            }
        }

        boolean isMentor = userDO.isMentorVerified() || userDO.isAvailableForSession() || (completedSessionsCount != null && completedSessionsCount > 0);
        Double ratingVal = isMentor ? userDO.getOverAllRating() : null;

        return UserBaseProfileDTO.builder()
                .rawUserId(userDO.getUserId())
                .userId(publicUserId)
                .fullName(userDO.getFullName())
                .jobProfileName(userDO.getJobProfileName())
                .profileImageUrl(profileUrl)
                .coverImageUrl(coverUrl)
                .city(userDO.getCity())
                .state(userDO.getState())
                .country(userDO.getCountry())
                .gender(userDO.getGender())
                .dob(userDO.getDob())
                .aboutMe(userDO.getAboutMe())
                .language(userDO.getLanguage())
                .userStatus(userDO.getUserStatus() != null ? userDO.getUserStatus().name() : null)
                .linkedinUrl(userDO.getLinkedinUrl())
                .githubUrl(userDO.getGithubUrl())
                .portfolioUrl(userDO.getPortfolioUrl())
                .twitterUrl(userDO.getTwitterUrl())
                .sessionDetails(ProfileSessionDTO.fromEntity(userDO, isMentor ? completedSessionsCount : null))
                .totalCompletedSessions(isMentor ? completedSessionsCount : null)
                .mentorRating(ratingVal)
                .rating(ratingVal)
                .skills(skillList)
                .education(educationList)
                .experiences(experienceList)
                .achievements(achievementList)
                .build();
    }

    @Override
    @CacheEvict(value = RedisConfig.CACHE_USERS, key = "#rawUserId")
    public void evictUserCache(Long rawUserId) {
        logger.info("Evicting Redis cache for user rawUserId={}", rawUserId);
    }
}
