package com.jobSifarish.job.service.impl;

import com.jobSifarish.configuration.RedisConfig;
import com.jobSifarish.exception.ResourceNotFoundException;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.job.dto.JobBaseDetailsDTO;
import com.jobSifarish.job.dto.RecruiterSummaryDTO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.job.entity.JobTypeDO;
import com.jobSifarish.job.service.JobCacheService;
import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.user.entity.SkillSetDO;
import com.jobSifarish.user.entity.UserDO;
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
import java.util.stream.Collectors;

@Service
public class JobCacheServiceImpl implements JobCacheService {

    private static final Logger logger = LoggerFactory.getLogger(JobCacheServiceImpl.class);

    @Autowired
    private JobDAO jobDAO;

    @Override
    @Cacheable(value = RedisConfig.CACHE_JOBS, key = "#rawJobId")
    @Transactional(readOnly = true)
    public JobBaseDetailsDTO getCachedJobBase(Long rawJobId) {
        logger.info("Cache MISS for job rawId={}. Fetching from PostgreSQL...", rawJobId);

        JobDO jobDO = jobDAO.findById(rawJobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + HashIdUtil.encode(HashIdUtil.IdType.JOB, rawJobId)));

        String publicJobId = HashIdUtil.encode(HashIdUtil.IdType.JOB, jobDO.getJobId());

        List<String> skills = jobDO.getSkillSetDOs() != null
                ? jobDO.getSkillSetDOs().stream().map(SkillSetDO::getSkill).collect(Collectors.toList())
                : Collections.emptyList();

        List<String> jobTypes = jobDO.getJobType() != null
                ? jobDO.getJobType().stream().map(JobTypeDO::getJobType).collect(Collectors.toList())
                : Collections.emptyList();

        UserDO poster = jobDO.getUserDO();
        RecruiterSummaryDTO recruiterSummary = null;
        Long posterUserId = null;

        if (poster != null) {
            posterUserId = poster.getUserId();
            String avatarUrl = null;
            try {
                if (poster.getProfileImageUrl() != null && !poster.getProfileImageUrl().isEmpty()) {
                    avatarUrl = AWSS3Utils.getS3DownloadUrl(poster.getProfileImageUrl());
                }
            } catch (Exception ignored) {
            }

            String designation = poster.getJobProfileName();
            if (designation == null || designation.trim().isEmpty()) {
                try {
                    if (poster.getProfessionalDOs() != null && !poster.getProfessionalDOs().isEmpty()) {
                        ProfessionalDO latest = poster.getProfessionalDOs().get(0);
                        if (latest != null && latest.getDesignation() != null && !latest.getDesignation().trim().isEmpty()) {
                            designation = latest.getDesignation();
                        }
                    }
                } catch (Exception ignored) {
                }
            }

            recruiterSummary = RecruiterSummaryDTO.builder()
                    .userId(HashIdUtil.encode(HashIdUtil.IdType.USER, poster.getUserId()))
                    .fullName(poster.getFullName())
                    .name(poster.getFullName())
                    .emailAddress(poster.getEmailAddress())
                    .profileImageUrl(avatarUrl)
                    .designation(designation)
                    .jobProfileName(designation)
                    .companyName(jobDO.getCompanyName())
                    .build();
        }

        return JobBaseDetailsDTO.builder()
                .rawJobId(jobDO.getJobId())
                .jobId(publicJobId)
                .jobTitle(jobDO.getJobTitle())
                .companyName(jobDO.getCompanyName())
                .description(jobDO.getDescription())
                .roleAndResponsibility(jobDO.getRoleAndResponsibility())
                .location(jobDO.getLocation())
                .workplaceType(jobDO.getWorkplaceType())
                .joiningType(jobDO.getJoiningType())
                .offerPackage(jobDO.getOfferPackage())
                .currency(jobDO.getCurrency())
                .expRequired(jobDO.getExpRequired())
                .maxExp(jobDO.getMaxExp())
                .jobStreams(jobDO.getJobStreams())
                .internalJobId(jobDO.getInternalJobId())
                .deadline(jobDO.getDeadline())
                .status(jobDO.getStatus())
                .remarks(jobDO.getRemarks())
                .postDate(jobDO.getPostDate())
                .createdAt(jobDO.getCreatedAt())
                .updatedAt(jobDO.getUpdatedAt())
                .posterUserId(posterUserId)
                .postedBy(recruiterSummary)
                .skills(skills)
                .jobTypes(jobTypes)
                .build();
    }

    @Override
    @CacheEvict(value = RedisConfig.CACHE_JOBS, key = "#rawJobId")
    public void evictJobCache(Long rawJobId) {
        logger.info("Evicting Redis cache for job rawId={}", rawJobId);
    }
}
