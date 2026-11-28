package com.jobSifarish.job.service.impl;

import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.enums.AwsResourceType;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.exception.ResourceNotFoundException;
import com.jobSifarish.exception.UnauthorizedException;
import com.jobSifarish.exception.AccountBlockedException;
import com.jobSifarish.exception.AccountNotVerifiedException;
import com.jobSifarish.exception.ForbiddenException;
import com.jobSifarish.job.dao.*;
import com.jobSifarish.job.dto.*;
import com.jobSifarish.job.entity.*;
import com.jobSifarish.job.service.JobCacheService;
import com.jobSifarish.job.service.JobService;
import com.jobSifarish.job.specification.JobSpecifications;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.user.dao.SkillSetDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.ProfessionalDO;
import com.jobSifarish.user.entity.SkillSetDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class JobServiceImpl implements JobService {

    private static final Logger logger = LoggerFactory.getLogger(JobServiceImpl.class);

    @Autowired
    private UserDAO userDAO;

    @Autowired
    private ApplyJobDAO applyJobDAO;

    @Autowired
    private JobDAO jobDAO;

    @Autowired
    private JobCacheService jobCacheService;

    @Autowired
    private SkillSetDAO skillDAO;

    @Autowired
    private JobTypeDAO jobTypeDAO;

    @Autowired
    private JobReportDAO jobReportDAO;

    @Autowired
    private JobBookmarkDAO bookmarkDAO;

    @Autowired
    private UserAuthContext userAuthContext;

    @Autowired(required = false)
    private NotificationEventPublisher eventPublisher;
    @Autowired(required = false)
    private com.jobSifarish.notification.service.NotificationService notificationService;
    // ==========================================
    // MODERN RESTful ATS & ENTERPRISE METHODS
    // ==========================================

    @Override
    @Transactional
    public ApiResponse<JobResponseDTO> postJob(JobRequest request) {
        UserDO recruiter = userAuthContext.getAuthenticatedUser();

        // Security & Verification Guards
        if (recruiter.isUserBlocked()) {
            throw new AccountBlockedException("Your account has been suspended. You cannot post jobs.");
        }
        if (!recruiter.isEmailVerified()) {
            throw new AccountNotVerifiedException("Only verified users can post jobs. Please verify your email address first.");
        }

        JobDO jobDO = new JobDO();
        jobDO.setJobTitle(request.getJobTitle());
        jobDO.setCompanyName(request.getCompanyName());
        jobDO.setDescription(request.getDescription());
        jobDO.setRoleAndResponsibility(request.getRoleAndResponsibility());
        jobDO.setLocation(request.getLocation());
        jobDO.setJoiningType(request.getJoiningType());
        jobDO.setWorkplaceType(request.getWorkplaceType());
        jobDO.setOfferPackage(request.getOfferPackage());
        if (request.getCurrency() != null && !request.getCurrency().trim().isEmpty()) {
            jobDO.setCurrency(request.getCurrency().trim());
        }
        jobDO.setExpRequired(request.getExpRequired() != null ? request.getExpRequired() : 0.0);
        jobDO.setMaxExp(request.getMaxExp());
        jobDO.setJobStreams(request.getJobStreams());
        jobDO.setInternalJobId(request.getInternalJobId());
        jobDO.setDeadline(request.getDeadline());
        jobDO.setViewsCount(0L);
        jobDO.setUserDO(recruiter);
        jobDO.setStatus(JobStatus.ACTIVE);

        long now = System.currentTimeMillis();
        jobDO.setPostDate(now);
        jobDO.setCreatedAt(now);
        jobDO.setUpdatedAt(now);

        // Map skills
        if (request.getSkills() != null && !request.getSkills().isEmpty()) {
            List<SkillSetDO> skillEntities = new ArrayList<>();
            for (String skillName : request.getSkills()) {
                if (skillName != null && !skillName.trim().isEmpty()) {
                    SkillSetDO skillDO = new SkillSetDO();
                    skillDO.setSkill(skillName.trim());
                    skillDO.setJobDO(jobDO);
                    skillEntities.add(skillDO);
                }
            }
            jobDO.setSkillSetDOs(skillEntities);
        }

        // Map job types
        if (request.getJobTypes() != null && !request.getJobTypes().isEmpty()) {
            List<JobTypeDO> jobTypeEntities = new ArrayList<>();
            for (String typeName : request.getJobTypes()) {
                if (typeName != null && !typeName.trim().isEmpty()) {
                    JobTypeDO typeDO = new JobTypeDO();
                    typeDO.setJobType(typeName.trim());
                    typeDO.setJobDO(jobDO);
                    jobTypeEntities.add(typeDO);
                }
            }
            jobDO.setJobType(jobTypeEntities);
        }

        JobDO saved = jobDAO.save(jobDO);
        logger.info("Job posted successfully with id={} by verified user={}", saved.getJobId(), recruiter.getUserId());
        return ApiResponse.success(201, "Job posted successfully", toJobResponseDTO(saved, recruiter));
    }

    @Override
    @Transactional
    public ApiResponse<JobResponseDTO> updateJob(String jobId, JobRequest request) {
        UserDO recruiter = userAuthContext.getAuthenticatedUser();
        Long rawId = parseJobId(jobId);

        JobDO jobDO = jobDAO.findById(rawId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        // Strict Ownership / Admin Authorization Gate
        boolean isOwner = jobDO.getUserDO() != null && jobDO.getUserDO().getUserId().equals(recruiter.getUserId());
        boolean isAdmin = recruiter.getUserRole() != null && recruiter.getUserRole().isAdmin();

        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the owner of this job posting can update its details.");
        }

        if (request.getJobTitle() != null && !request.getJobTitle().trim().isEmpty())
            jobDO.setJobTitle(request.getJobTitle().trim());
        if (request.getCompanyName() != null && !request.getCompanyName().trim().isEmpty())
            jobDO.setCompanyName(request.getCompanyName().trim());
        if (request.getDescription() != null && !request.getDescription().trim().isEmpty())
            jobDO.setDescription(request.getDescription().trim());
        if (request.getRoleAndResponsibility() != null && !request.getRoleAndResponsibility().trim().isEmpty())
            jobDO.setRoleAndResponsibility(request.getRoleAndResponsibility().trim());
        if (request.getLocation() != null && !request.getLocation().trim().isEmpty())
            jobDO.setLocation(request.getLocation().trim());
        if (request.getJoiningType() != null && !request.getJoiningType().trim().isEmpty())
            jobDO.setJoiningType(request.getJoiningType().trim());
        if (request.getWorkplaceType() != null && !request.getWorkplaceType().trim().isEmpty())
            jobDO.setWorkplaceType(request.getWorkplaceType().trim());
        if (request.getOfferPackage() != null && !request.getOfferPackage().trim().isEmpty())
            jobDO.setOfferPackage(request.getOfferPackage().trim());
        if (request.getCurrency() != null && !request.getCurrency().trim().isEmpty())
            jobDO.setCurrency(request.getCurrency().trim());
        if (request.getExpRequired() != null) jobDO.setExpRequired(request.getExpRequired());
        if (request.getMaxExp() != null) jobDO.setMaxExp(request.getMaxExp());
        if (request.getJobStreams() != null && !request.getJobStreams().trim().isEmpty())
            jobDO.setJobStreams(request.getJobStreams().trim());
        if (request.getInternalJobId() != null && !request.getInternalJobId().trim().isEmpty())
            jobDO.setInternalJobId(request.getInternalJobId().trim());
        if (request.getDeadline() != null) jobDO.setDeadline(request.getDeadline());
        if (request.getStatus() != null) jobDO.setStatus(request.getStatus());

        jobDO.setUpdatedAt(System.currentTimeMillis());

        if (request.getSkills() != null) {
            List<SkillSetDO> skillEntities = new ArrayList<>();
            for (String skillName : request.getSkills()) {
                if (skillName != null && !skillName.trim().isEmpty()) {
                    SkillSetDO skillDO = new SkillSetDO();
                    skillDO.setSkill(skillName.trim());
                    skillDO.setJobDO(jobDO);
                    skillEntities.add(skillDO);
                }
            }
            jobDO.setSkillSetDOs(skillEntities);
        }

        if (request.getJobTypes() != null) {
            List<JobTypeDO> jobTypeEntities = new ArrayList<>();
            for (String typeName : request.getJobTypes()) {
                if (typeName != null && !typeName.trim().isEmpty()) {
                    JobTypeDO typeDO = new JobTypeDO();
                    typeDO.setJobType(typeName.trim());
                    typeDO.setJobDO(jobDO);
                    jobTypeEntities.add(typeDO);
                }
            }
            jobDO.setJobType(jobTypeEntities);
        }

        JobDO saved = jobDAO.save(jobDO);
        if (jobCacheService != null) jobCacheService.evictJobCache(rawId);
        logger.info("Job id={} updated successfully by user={}", saved.getJobId(), recruiter.getUserId());
        return ApiResponse.success("Job updated successfully", toJobResponseDTO(saved, recruiter));
    }

    @Override
    @Transactional
    public ApiResponse<Void> deleteJob(String jobId) {
        UserDO recruiter = userAuthContext.getAuthenticatedUser();
        Long rawId = parseJobId(jobId);

        JobDO jobDO = jobDAO.findById(rawId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        // Strict Ownership / Admin Authorization Gate
        boolean isOwner = jobDO.getUserDO() != null && jobDO.getUserDO().getUserId().equals(recruiter.getUserId());
        boolean isAdmin = recruiter.getUserRole() != null && recruiter.getUserRole().isAdmin();

        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the owner of this job posting or an admin can delete it.");
        }

        jobDO.setStatus(JobStatus.DELETED);
        jobDO.setUpdatedAt(System.currentTimeMillis());
        jobDAO.save(jobDO);
        if (jobCacheService != null) jobCacheService.evictJobCache(rawId);

        logger.info("Job id={} deleted successfully by user={}", rawId, recruiter.getUserId());
        return ApiResponse.messageOnly(200, "Job deleted successfully");
    }

    @Override
    @Transactional
    public ApiResponse<JobResponseDTO> updateJobStatus(String jobId, JobStatus newStatus) {
        return updateJobStatus(jobId, newStatus, null);
    }

    @Override
    @Transactional
    public ApiResponse<JobResponseDTO> updateJobStatus(String jobId, JobStatus newStatus, String remarks) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Job status is required.");
        }
        UserDO user = userAuthContext.getAuthenticatedUser();
        Long rawId = parseJobId(jobId);

        JobDO jobDO = jobDAO.findById(rawId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        boolean isOwner = jobDO.getUserDO() != null && jobDO.getUserDO().getUserId().equals(user.getUserId());
        boolean isAdmin = user.getUserRole() != null && user.getUserRole().isAdmin();

        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the owner of this job posting or an admin can modify its status.");
        }

        jobDO.setStatus(newStatus);
        if (remarks != null && !remarks.trim().isEmpty()) {
            jobDO.setRemarks(remarks.trim());
        }
        jobDO.setUpdatedAt(System.currentTimeMillis());
        JobDO saved = jobDAO.save(jobDO);
        if (jobCacheService != null) jobCacheService.evictJobCache(rawId);

        logger.info("Job id={} status updated to {} with remarks='{}' by user={}", rawId, newStatus, jobDO.getRemarks(), user.getUserId());
        return ApiResponse.success("Job status updated successfully to " + newStatus, toJobResponseDTO(saved, user));
    }

    @Override
    @Transactional
    public ApiResponse<JobResponseDTO> getJobById(String jobId) {
        Long rawId = parseJobId(jobId);

        // Increment views count in database
        JobDO jobDO = jobDAO.findById(rawId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));
        jobDO.setViewsCount((jobDO.getViewsCount() != null ? jobDO.getViewsCount() : 0L) + 1L);
        jobDAO.save(jobDO);

        // Fetch base static job details from Redis cache (sub-millisecond)
        JobBaseDetailsDTO baseDTO = (jobCacheService != null)
                ? jobCacheService.getCachedJobBase(rawId)
                : null;

        UserDO currentUser = userAuthContext.getOptionalAuthenticatedUser().orElse(null);
        return ApiResponse.success("Job details fetched successfully", stitchJobResponse(baseDTO, jobDO, currentUser));
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobResponseDTO>> searchJobs(JobSearchFilterDTO filter) {
        UserDO currentUser = userAuthContext.getOptionalAuthenticatedUser().orElse(null);
        Long excludeUserId = currentUser != null ? currentUser.getUserId() : null;

        Specification<JobDO> spec = JobSpecifications.buildSearchSpecification(filter, excludeUserId);

        int pageNo = Math.max(1, filter.getPageNo());
        int noOfRecords = Math.max(1, filter.getNoOfRecords());

        Sort.Direction direction = "ASC".equalsIgnoreCase(filter.getSortOrder()) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sortByField = "postDate";
        if ("expRequired".equalsIgnoreCase(filter.getSortBy())) {
            sortByField = "expRequired";
        } else if ("companyName".equalsIgnoreCase(filter.getSortBy())) {
            sortByField = "companyName";
        }

        Pageable pageable = PageRequest.of(pageNo - 1, noOfRecords, Sort.by(direction, sortByField));
        Page<JobDO> jobPage = jobDAO.findAll(spec, pageable);

        List<JobResponseDTO> dtoList = jobPage.getContent().stream()
                .map(job -> toJobResponseDTO(job, currentUser, filter.getSkills(), filter.getLocation()))
                .collect(Collectors.toList());

        PageMetadata pageMetadata = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(noOfRecords)
                .totalPages(jobPage.getTotalPages())
                .totalRecords(jobPage.getTotalElements())
                .build();

        return ApiResponse.success("Jobs fetched successfully", dtoList, pageMetadata);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobResponseDTO>> getSuggestedJobs(String location, List<String> skills, int pageNo, int noOfRecords) {
        UserDO currentUser = userAuthContext.getOptionalAuthenticatedUser().orElse(null);

        int pageNum = Math.max(1, pageNo);
        int pageSize = Math.max(1, noOfRecords);

        Long excludeUserId = currentUser != null ? currentUser.getUserId() : null;

        JobSearchFilterDTO filter = JobSearchFilterDTO.builder()
                .location(location)
                .skills(skills)
                .build();

        Specification<JobDO> spec = JobSpecifications.buildSearchSpecification(filter, excludeUserId);
        List<JobDO> allActiveJobs = jobDAO.findAll(spec);

        Set<Long> appliedJobIds = Collections.emptySet();
        if (currentUser != null && currentUser.getUserId() != null) {
            List<Long> ids = applyJobDAO.findAppliedJobIdsByUserId(currentUser.getUserId());
            if (ids != null && !ids.isEmpty()) {
                appliedJobIds = new HashSet<>(ids);
            }
        }

        final Set<Long> finalAppliedIds = appliedJobIds;
        List<JobResponseDTO> scoredJobs = allActiveJobs.stream()
                .filter(job -> !finalAppliedIds.contains(job.getJobId()))
                .map(job -> toJobResponseDTO(job, currentUser, skills, location))
                .sorted((j1, j2) -> {
                    int s1 = j1.getMatchScore() != null ? j1.getMatchScore() : 0;
                    int s2 = j2.getMatchScore() != null ? j2.getMatchScore() : 0;
                    if (s1 != s2) return Integer.compare(s2, s1);
                    long d1 = j1.getPostDate() != null ? j1.getPostDate() : 0L;
                    long d2 = j2.getPostDate() != null ? j2.getPostDate() : 0L;
                    return Long.compare(d2, d1);
                })
                .collect(Collectors.toList());

        int totalRecords = scoredJobs.size();
        int totalPages = (int) Math.ceil((double) totalRecords / pageSize);
        int fromIndex = Math.min((pageNum - 1) * pageSize, totalRecords);
        int toIndex = Math.min(fromIndex + pageSize, totalRecords);

        List<JobResponseDTO> pagedList = scoredJobs.subList(fromIndex, toIndex);

        PageMetadata pageMetadata = PageMetadata.builder()
                .pageNo(pageNum)
                .noOfRecords(pageSize)
                .totalPages(totalPages)
                .totalRecords(totalRecords)
                .build();

        return ApiResponse.success("Suggested jobs fetched successfully", pagedList, pageMetadata);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobResponseDTO>> getMyPostedJobs(int pageNo, int noOfRecords, JobStatus status) {
        UserDO recruiter = userAuthContext.getAuthenticatedUser();

        int pageNum = Math.max(1, pageNo);
        int pageSize = Math.max(1, noOfRecords);
        Pageable pageable = PageRequest.of(pageNum - 1, pageSize);

        Page<JobDO> jobPage;
        if (status != null) {
            jobPage = jobDAO.findByUserDO_UserIdAndStatusOrderByPostDateDesc(recruiter.getUserId(), status, pageable);
        } else {
            jobPage = jobDAO.findByUserDO_UserIdOrderByPostDateDesc(recruiter.getUserId(), pageable);
        }

        List<JobResponseDTO> dtoList = jobPage.getContent().stream()
                .map(job -> toJobResponseDTO(job, recruiter))
                .collect(Collectors.toList());

        PageMetadata pageMetadata = PageMetadata.builder()
                .pageNo(pageNum)
                .noOfRecords(pageSize)
                .totalPages(jobPage.getTotalPages())
                .totalRecords(jobPage.getTotalElements())
                .build();

        return ApiResponse.success("Posted jobs fetched successfully", dtoList, pageMetadata);
    }

    @Override
    @Transactional
    public ApiResponse<JobApplicationResponseDTO> applyJob(String jobId, JobApplicationRequestDTO request) {
        UserDO candidate = userAuthContext.getAuthenticatedUser();
        Long rawJobId = parseJobId(jobId);
        JobDO jobDO = jobDAO.findById(rawJobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));
        if (jobDO.getStatus() == JobStatus.CLOSED || jobDO.getStatus() == JobStatus.ARCHIVED || jobDO.getStatus() == JobStatus.DELETED) {
            return ApiResponse.error(400, "This job posting is no longer active");
        }
        if (jobDO.getUserDO().getUserId().equals(candidate.getUserId())) {
            return ApiResponse.error(400, "You cannot apply to your own posted job");
        }
        Optional<ApplyJobDO> existingApp = applyJobDAO.findByJobDO_JobIdAndJobAppliedBy_UserId(rawJobId, candidate.getUserId());
        ApplyJobDO applyDO;
        boolean isReactivation = false;

        if (existingApp.isPresent()) {
            ApplyJobDO prev = existingApp.get();
            if (prev.getStage() == ApplicationStage.WITHDRAWN || !prev.isStatus()) {
                applyDO = prev;
                isReactivation = true;
            } else {
                return ApiResponse.error(409, "You have already applied for this job");
            }
        } else {
            applyDO = new ApplyJobDO();
            applyDO.setJobDO(jobDO);
            applyDO.setJobAppliedBy(candidate);
        }

        String resumePath = request != null ? request.getResumePath() : null;
        String uploadUrl = null;
        if (request != null && request.getFileName() != null && !request.getFileName().trim().isEmpty()) {
            try {
                String originalFilename = request.getFileName().trim();
                String ext = originalFilename.contains(".")
                        ? originalFilename.substring(originalFilename.lastIndexOf("."))
                        : ".pdf";
                String storageFileName = "resume_" + System.currentTimeMillis() + ext;
                String fullPath = AWSS3Utils.generateFilePath(AwsResourceType.DOCUMENTS, String.valueOf(candidate.getUserId()), storageFileName);
                uploadUrl = AWSS3Utils.generateFileUploadUrl(fullPath);
                resumePath = fullPath;
            } catch (Exception ex) {
                logger.warn("Could not generate S3 upload URL during application: {}", ex.getMessage());
            }
        }

        if (request != null && request.getMessage() != null) {
            applyDO.setMessageString(request.getMessage());
        }
        if (resumePath != null) {
            applyDO.setResumePath(resumePath);
        }
        applyDO.setStage(ApplicationStage.APPLIED);
        applyDO.setStatus(true);
        long now = System.currentTimeMillis();
        applyDO.setAppliedDate(now);
        applyDO.setUpdatedAt(now);
        ApplyJobDO saved = applyJobDAO.save(applyDO);

        try {
            if (notificationService != null && jobDO.getUserDO() != null
                    && !jobDO.getUserDO().getUserId().equals(candidate.getUserId())) {
                String notifMsg = "applied on your posted job";
                notificationService.createAndSendNotification(
                        candidate,
                        jobDO.getUserDO(),
                        Constants.JOB_APPLY,
                        jobDO.getJobId(),
                        notifMsg
                );
                logger.info("Sent job_apply notification to poster user={} for job={}",
                        jobDO.getUserDO().getUserId(), jobDO.getJobId());
            }
        } catch (Exception ex) {
            logger.warn("Could not dispatch job application notification: {}", ex.getMessage());
        }

        logger.info("Candidate user={} {} application for job={} hasResume={}",
                candidate.getUserId(), (isReactivation ? "re-applied (reactivated)" : "applied"), rawJobId, (applyDO.getResumePath() != null));
        JobApplicationResponseDTO responseDTO = toJobApplicationResponseDTO(saved);
        if (uploadUrl != null) {
            responseDTO.setUploadUrl(uploadUrl);
        }
        return ApiResponse.success(201, "Job application submitted successfully", responseDTO);
    }
    @Override
    @Transactional
    public ApiResponse<JobApplicationResponseDTO> updateCandidateApplication(String applicationId, UpdateJobApplicationRequestDTO request) {
        UserDO candidate = userAuthContext.getAuthenticatedUser();
        Long rawAppId = parseApplicationId(applicationId);
        ApplyJobDO applyDO = applyJobDAO.findById(rawAppId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));
        if (applyDO.getJobAppliedBy() == null || !applyDO.getJobAppliedBy().getUserId().equals(candidate.getUserId())) {
            throw new ForbiddenException("You are not authorized to update this application");
        }
        if (applyDO.getStage() != null && applyDO.getStage() != ApplicationStage.APPLIED && applyDO.getStage() != ApplicationStage.REVIEWING) {
            return ApiResponse.error(400, "Application cannot be updated because it has already reached stage: " + applyDO.getStage());
        }
        if (request != null && request.getMessage() != null && !request.getMessage().trim().isEmpty()) {
            applyDO.setMessageString(request.getMessage().trim());
        }
        String oldResumePath = applyDO.getResumePath();
        String newResumePath = null;
        String uploadUrl = null;
        if (request != null && request.getFileName() != null && !request.getFileName().trim().isEmpty()) {
            try {
                String originalFilename = request.getFileName().trim();
                String ext = originalFilename.contains(".")
                        ? originalFilename.substring(originalFilename.lastIndexOf("."))
                        : ".pdf";
                String storageFileName = "resume_" + System.currentTimeMillis() + ext;
                String fullPath = AWSS3Utils.generateFilePath(AwsResourceType.DOCUMENTS, String.valueOf(candidate.getUserId()), storageFileName);
                uploadUrl = AWSS3Utils.generateFileUploadUrl(fullPath);
                newResumePath = fullPath;
                applyDO.setResumePath(fullPath);
            } catch (Exception ex) {
                logger.warn("Could not generate S3 upload URL for application update: {}", ex.getMessage());
            }
        } else if (request != null && request.getResumePath() != null && !request.getResumePath().trim().isEmpty()) {
            newResumePath = request.getResumePath().trim();
            applyDO.setResumePath(newResumePath);
        }
        // Clean up previously stored resume from S3 if a new resume is being attached
        if (newResumePath != null && oldResumePath != null && !oldResumePath.trim().isEmpty() && !oldResumePath.equals(newResumePath)) {
            try {
                String cleanOldPath = oldResumePath.trim();
                if (!cleanOldPath.startsWith("http://") && !cleanOldPath.startsWith("https://")) {
                    AWSS3Utils.deleteFile(cleanOldPath);
                    logger.info("Deleted previous resume from S3: {}", cleanOldPath);
                }
            } catch (Exception ex) {
                logger.warn("Could not delete old resume from S3 ({}): {}", oldResumePath, ex.getMessage());
            }
        }
        applyDO.setUpdatedAt(System.currentTimeMillis());
        ApplyJobDO saved = applyJobDAO.save(applyDO);
        logger.info("Candidate user={} updated application={}", candidate.getUserId(), rawAppId);
        JobApplicationResponseDTO responseDTO = toJobApplicationResponseDTO(saved);
        if (uploadUrl != null) {
            responseDTO.setUploadUrl(uploadUrl);
        }
        return ApiResponse.success(200, "Job application updated successfully", responseDTO);
    }
    @Override
    @Transactional(readOnly = true)
    public ApiResponse<Map<String, String>> getApplicationResumeUrl(String applicationId) {
        Long rawAppId = parseApplicationId(applicationId);
        ApplyJobDO applyDO = applyJobDAO.findById(rawAppId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        if (applyDO.getResumePath() == null || applyDO.getResumePath().trim().isEmpty()) {
            return ApiResponse.error(404, "No resume attached to this application");
        }

        String rawResume = applyDO.getResumePath().trim();
        String downloadUrl = rawResume;
        if (!rawResume.startsWith("http://") && !rawResume.startsWith("https://")) {
            try {
                String s3Url = AWSS3Utils.getS3DownloadUrl(rawResume);
                if (s3Url != null) {
                    downloadUrl = s3Url;
                }
            } catch (Exception ex) {
                logger.warn("Could not generate S3 download URL: {}", ex.getMessage());
            }
        }

        Map<String, String> data = Map.of(
                "applicationId", applicationId,
                "resumePath", rawResume,
                "downloadUrl", downloadUrl,
                "resumeUrl", downloadUrl
        );
        return ApiResponse.success(200, "Resume download URL fetched successfully", data);
    }

    @Override
    @Transactional
    public ApiResponse<Void> withdrawApplication(String applicationId) {
        UserDO candidate = userAuthContext.getAuthenticatedUser();
        Long rawAppId = parseApplicationId(applicationId);

        ApplyJobDO applyDO = applyJobDAO.findById(rawAppId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        if (!applyDO.getJobAppliedBy().getUserId().equals(candidate.getUserId())) {
            throw new ForbiddenException("You are not authorized to withdraw this application");
        }

        applyDO.setStage(ApplicationStage.WITHDRAWN);
        applyDO.setStatus(false);
        applyDO.setUpdatedAt(System.currentTimeMillis());
        applyJobDAO.save(applyDO);

        return ApiResponse.messageOnly(200, "Job application withdrawn successfully");
    }

        @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<AppliedJobResponseDTO>> getMyAppliedJobs() {
        return getMyAppliedJobs(null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<AppliedJobResponseDTO>> getMyAppliedJobs(Integer pageNo, Integer noOfRecords) {
        UserDO candidate = userAuthContext.getAuthenticatedUser();

        List<ApplyJobDO> appList;
        PageMetadata pageMetadata = null;

        if (pageNo != null && noOfRecords != null && noOfRecords > 0) {
            int pageNum = Math.max(1, pageNo);
            int pageSize = Math.max(1, noOfRecords);
            Pageable pageable = PageRequest.of(pageNum - 1, pageSize);
            Page<ApplyJobDO> appPage = applyJobDAO.findByJobAppliedBy_UserIdOrderByAppliedDateDesc(candidate.getUserId(), pageable);
            appList = appPage.getContent();
            pageMetadata = PageMetadata.builder()
                    .pageNo(pageNum)
                    .noOfRecords(pageSize)
                    .totalPages(appPage.getTotalPages())
                    .totalRecords(appPage.getTotalElements())
                    .build();
        } else {
            appList = applyJobDAO.findByJobAppliedBy_UserIdOrderByAppliedDateDesc(candidate.getUserId());
        }

        List<AppliedJobResponseDTO> dtoList = appList.stream()
                .map(this::toAppliedJobResponseDTO)
                .collect(Collectors.toList());

        if (pageMetadata != null) {
            return ApiResponse.success("Applied jobs fetched successfully", dtoList, pageMetadata);
        }
        return ApiResponse.success("Applied jobs fetched successfully", dtoList);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<AppliedJobResponseDTO>> getAllPlatformAppliedJobs(Integer pageNo, Integer noOfRecords) {
        UserDO adminUser = userAuthContext.getAuthenticatedUser();
        if (adminUser.getUserRole() == null || !adminUser.getUserRole().isAdmin()) {
            throw new ForbiddenException("Only admins can view platform-wide job applications");
        }

        List<ApplyJobDO> appList;
        PageMetadata pageMetadata = null;

        if (pageNo != null && noOfRecords != null && noOfRecords > 0) {
            int pageNum = Math.max(1, pageNo);
            int pageSize = Math.max(1, noOfRecords);
            Pageable pageable = PageRequest.of(pageNum - 1, pageSize);
            Page<ApplyJobDO> appPage = applyJobDAO.findAllByOrderByAppliedDateDesc(pageable);
            appList = appPage.getContent();
            pageMetadata = PageMetadata.builder()
                    .pageNo(pageNum)
                    .noOfRecords(pageSize)
                    .totalPages(appPage.getTotalPages())
                    .totalRecords(appPage.getTotalElements())
                    .build();
        } else {
            appList = applyJobDAO.findAllByOrderByAppliedDateDesc();
        }

        List<AppliedJobResponseDTO> dtoList = appList.stream()
                .map(this::toAppliedJobResponseDTO)
                .collect(Collectors.toList());

        if (pageMetadata != null) {
            return ApiResponse.success("Platform job applications fetched successfully", dtoList, pageMetadata);
        }
        return ApiResponse.success("Platform job applications fetched successfully", dtoList);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobApplicantResponseDTO>> getJobApplicants(String jobId) {
        UserDO recruiter = userAuthContext.getAuthenticatedUser();
        Long rawJobId = parseJobId(jobId);

        JobDO jobDO = jobDAO.findById(rawJobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        boolean isOwner = jobDO.getUserDO() != null && jobDO.getUserDO().getUserId().equals(recruiter.getUserId());
        boolean isAdmin = recruiter.getUserRole() != null && recruiter.getUserRole().isAdmin();
        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the owner or an admin can view applicants for this job");
        }

        List<ApplyJobDO> applications = applyJobDAO.findByJobDO_JobId(rawJobId);

        // Batch query applicant skills to avoid N+1 queries
        Set<Long> userIds = applications.stream()
                .map(ApplyJobDO::getJobAppliedBy)
                .filter(Objects::nonNull)
                .map(UserDO::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, List<String>> skillsByUser = new HashMap<>();
        if (!userIds.isEmpty() && skillDAO != null) {
            try {
                List<Object[]> rows = skillDAO.findSkillsByUserIds(userIds);
                if (rows != null) {
                    for (Object[] r : rows) {
                        Long uid = (Long) r[0];
                        String skillName = (String) r[1];
                        if (uid != null && skillName != null && !skillName.trim().isEmpty()) {
                            skillsByUser.computeIfAbsent(uid, k -> new ArrayList<>()).add(skillName.trim());
                        }
                    }
                }
            } catch (Exception ex) {
                logger.warn("Could not batch load skills for applicants: {}", ex.getMessage());
            }
        }

        List<JobApplicantResponseDTO> dtoList = applications.stream()
                .map(app -> toJobApplicantResponseDTO(app, skillsByUser))
                .collect(Collectors.toList());

        return ApiResponse.success("Job applicants fetched successfully", dtoList);
    }

    @Override
    @Transactional
    public ApiResponse<JobApplicationResponseDTO> updateApplicantStage(String applicationId, ApplicantStageUpdateRequestDTO request) {
        UserDO recruiter = userAuthContext.getAuthenticatedUser();
        Long rawAppId = parseApplicationId(applicationId);

        ApplyJobDO applyDO = applyJobDAO.findById(rawAppId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        boolean isOwner = applyDO.getJobDO().getUserDO() != null && applyDO.getJobDO().getUserDO().getUserId().equals(recruiter.getUserId());
        boolean isAdmin = recruiter.getUserRole() != null && recruiter.getUserRole().isAdmin();
        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the owner or an admin can manage applicants for this job");
        }

        applyDO.setStage(request.getStage());
        if (request.getRecruiterNotes() != null) {
            applyDO.setRecruiterNotes(request.getRecruiterNotes());
        }
        applyDO.setUpdatedAt(System.currentTimeMillis());

        ApplyJobDO saved = applyJobDAO.save(applyDO);
        logger.info("Applicant app={} stage updated to {} by recruiter={}", rawAppId, request.getStage(), recruiter.getUserId());

        if (eventPublisher != null && applyDO.getJobAppliedBy() != null) {
            String jobTitle = applyDO.getJobDO() != null ? applyDO.getJobDO().getJobTitle() : "the job opening";
            eventPublisher.publish(recruiter, applyDO.getJobAppliedBy(), NotificationType.JOB_STAGE_UPDATED, applyDO.getId(),
                    "Your application status for " + jobTitle + " was updated to " + request.getStage());
        }

        return ApiResponse.success("Applicant stage updated to " + request.getStage(), toJobApplicationResponseDTO(saved));
    }

    @Override
    @Transactional
    public ApiResponse<JobApplicationResponseDTO> updateApplicantNotes(String applicationId, ApplicantNotesUpdateRequestDTO request) {
        UserDO recruiter = userAuthContext.getAuthenticatedUser();
        Long rawAppId = parseApplicationId(applicationId);

        ApplyJobDO applyDO = applyJobDAO.findById(rawAppId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        boolean isOwner = applyDO.getJobDO().getUserDO() != null && applyDO.getJobDO().getUserDO().getUserId().equals(recruiter.getUserId());
        boolean isAdmin = recruiter.getUserRole() != null && recruiter.getUserRole().isAdmin();
        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the owner or an admin can manage notes for this job application");
        }

        applyDO.setRecruiterNotes(request.getNotes());
        applyDO.setUpdatedAt(System.currentTimeMillis());

        ApplyJobDO saved = applyJobDAO.save(applyDO);
        logger.info("Applicant app={} notes updated by recruiter/admin={}", rawAppId, recruiter.getUserId());

        return ApiResponse.success("Recruiter notes updated successfully", toJobApplicationResponseDTO(saved));
    }

    @Override
    @Transactional
    public ApiResponse<Boolean> toggleBookmark(String jobId) {
        UserDO user = userAuthContext.getAuthenticatedUser();
        Long rawJobId = parseJobId(jobId);

        JobDO jobDO = jobDAO.findById(rawJobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        JobBookmarkDO existing = bookmarkDAO.checkIsAlreadyBookmarked(user.getUserId(), jobDO);
        if (existing != null) {
            bookmarkDAO.delete(existing);
            return ApiResponse.success("Job bookmark removed", false);
        } else {
            JobBookmarkDO bookmark = new JobBookmarkDO();
            bookmark.setJobBookmarkBy(user);
            bookmark.setJobDO(jobDO);
            bookmark.setBookmarkTime(System.currentTimeMillis());
            bookmarkDAO.save(bookmark);
            return ApiResponse.success("Job bookmarked successfully", true);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobResponseDTO>> getBookmarkedJobs(int pageNo, int noOfRecords) {
        UserDO user = userAuthContext.getAuthenticatedUser();

        int pageNum = Math.max(1, pageNo);
        int pageSize = Math.max(1, noOfRecords);
        Pageable pageable = PageRequest.of(pageNum - 1, pageSize);

        Page<JobBookmarkDO> bookmarks = bookmarkDAO.getJobBookmarkDOListByUser(user.getUserId(), pageable);

        List<JobResponseDTO> dtoList = bookmarks.getContent().stream()
                .map(bm -> toJobResponseDTO(bm.getJobDO(), user))
                .collect(Collectors.toList());

        PageMetadata pageMetadata = PageMetadata.builder()
                .pageNo(pageNum)
                .noOfRecords(pageSize)
                .totalPages(bookmarks.getTotalPages())
                .totalRecords(bookmarks.getTotalElements())
                .build();

        return ApiResponse.success("Bookmarked jobs fetched successfully", dtoList, pageMetadata);
    }

    @Override
    @Transactional
    public ApiResponse<Void> reportJob(String jobId, JobReportRequestDTO request) {
        UserDO user = userAuthContext.getAuthenticatedUser();
        Long rawId = parseJobId(jobId);

        JobDO jobDO = jobDAO.findById(rawId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        JobReportDO existing = jobReportDAO.checkIsAlreadyReported(user.getUserId(), jobDO.getJobId());
        if (existing != null && existing.getJobReportId() != null) {
            return ApiResponse.messageOnly(409, "You have already reported this job posting.");
        }

        JobReportDO report = new JobReportDO();
        report.setJobReportedBy(user);
        report.setJobDO(jobDO);
        report.setReportedTime(System.currentTimeMillis());
        report.setComments(request != null ? request.getComments() : null);

        jobReportDAO.save(report);
        logger.info("User id={} reported job id={} reason='{}'", user.getUserId(), rawId, report.getComments());

        return ApiResponse.messageOnly(200, "Job reported successfully. Our trust & safety team will review it.");
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobReportResponseDTO>> getJobReports(String jobId, int pageNo, int noOfRecords) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long rawId = parseJobId(jobId);

        JobDO jobDO = jobDAO.findById(rawId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        boolean isOwner = jobDO.getUserDO() != null && jobDO.getUserDO().getUserId().equals(currentUser.getUserId());
        boolean isAdmin = currentUser.getUserRole() != null && currentUser.getUserRole().isAdmin();

        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the owner of this job posting or an admin can view its reports.");
        }

        int pageNum = Math.max(1, pageNo);
        int pageSize = Math.max(1, noOfRecords);
        Pageable pageable = PageRequest.of(pageNum - 1, pageSize);

        Page<JobReportDO> reportPage = jobReportDAO.getJobReportedListByJobId(rawId, pageable);

        List<JobReportResponseDTO> dtoList = reportPage.getContent().stream()
                .map(r -> toJobReportResponseDTO(r, isAdmin))
                .collect(Collectors.toList());

        PageMetadata pageMetadata = PageMetadata.builder()
                .pageNo(pageNum)
                .noOfRecords(pageSize)
                .totalPages(reportPage.getTotalPages())
                .totalRecords(reportPage.getTotalElements())
                .build();

        return ApiResponse.success("Job reports fetched successfully", dtoList, pageMetadata);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobReportResponseDTO>> getMyReportedJobs(int pageNo, int noOfRecords) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();

        int pageNum = Math.max(1, pageNo);
        int pageSize = Math.max(1, noOfRecords);
        Pageable pageable = PageRequest.of(pageNum - 1, pageSize);

        Page<JobReportDO> reportPage = jobReportDAO.getJobReportedListByUser(currentUser.getUserId(), pageable);

        List<JobReportResponseDTO> dtoList = reportPage.getContent().stream()
                .map(r -> toJobReportResponseDTO(r, false))
                .collect(Collectors.toList());

        PageMetadata pageMetadata = PageMetadata.builder()
                .pageNo(pageNum)
                .noOfRecords(pageSize)
                .totalPages(reportPage.getTotalPages())
                .totalRecords(reportPage.getTotalElements())
                .build();

        return ApiResponse.success("My reported jobs fetched successfully", dtoList, pageMetadata);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<List<JobReportResponseDTO>> getAllPlatformJobReports(int pageNo, int noOfRecords) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        if (currentUser.getUserRole() == null || !currentUser.getUserRole().isAdmin()) {
            throw new ForbiddenException("Only system administrators can access platform-wide job reports.");
        }

        int pageNum = Math.max(1, pageNo);
        int pageSize = Math.max(1, noOfRecords);
        Pageable pageable = PageRequest.of(pageNum - 1, pageSize);

        Page<JobReportDO> reportPage = jobReportDAO.findAllByOrderByReportedTimeDesc(pageable);

        List<JobReportResponseDTO> dtoList = reportPage.getContent().stream()
                .map(r -> toJobReportResponseDTO(r, true))
                .collect(Collectors.toList());

        PageMetadata pageMetadata = PageMetadata.builder()
                .pageNo(pageNum)
                .noOfRecords(pageSize)
                .totalPages(reportPage.getTotalPages())
                .totalRecords(reportPage.getTotalElements())
                .build();

        return ApiResponse.success("Platform job reports fetched successfully", dtoList, pageMetadata);
    }

    private JobReportResponseDTO toJobReportResponseDTO(JobReportDO report, boolean isAdmin) {
        if (report == null) return null;

        UserDO reporter = report.getJobReportedBy();
        JobDO job = report.getJobDO();

        return JobReportResponseDTO.builder()
                .reportId(report.getJobReportId() != null ? HashIdUtil.encode(report.getJobReportId()) : null)
                .comments(report.getComments())
                .reportedTime(report.getReportedTime())
                .reportedByUserId(reporter != null ? HashIdUtil.encode(reporter.getUserId()) : null)
                .reportedByUserName(reporter != null ? reporter.getFullName() : null)
                .reportedByUserEmail((isAdmin && reporter != null) ? reporter.getEmailAddress() : null)
                .jobId(job != null ? HashIdUtil.encode(job.getJobId()) : null)
                .jobTitle(job != null ? job.getJobTitle() : null)
                .companyName(job != null ? job.getCompanyName() : null)
                .location(job != null ? job.getLocation() : null)
                .jobStatus(job != null && job.getStatus() != null ? job.getStatus().name() : null)
                .build();
    }

    private MatchResult calculateMatchDetails(JobDO jobDO, UserDO currentUser, List<String> guestSkills, String guestLocation) {
        List<String> jobSkills = jobDO.getSkillSetDOs() != null
                ? jobDO.getSkillSetDOs().stream().map(SkillSetDO::getSkill).filter(Objects::nonNull).map(String::trim).collect(Collectors.toList())
                : Collections.emptyList();

        Set<String> candidateSkills = new HashSet<>();
        String candidateCity = null;
        String candidateProfile = null;
        Double candidateExp = null;

        // Recruiter viewing their own job doesn't need candidate matching score
        if (currentUser != null && jobDO.getUserDO() != null && currentUser.getUserId().equals(jobDO.getUserDO().getUserId())) {
            return new MatchResult(null, Collections.emptyList(), Collections.emptyList());
        }

        if (currentUser != null) {
            try {
                if (currentUser.getSkillSetDOs() != null) {
                    for (SkillSetDO s : currentUser.getSkillSetDOs()) {
                        if (s != null && s.getSkill() != null && !s.getSkill().trim().isEmpty()) {
                            candidateSkills.add(s.getSkill().trim().toLowerCase());
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            if (currentUser.getCity() != null) candidateCity = currentUser.getCity().trim().toLowerCase();
            if (currentUser.getJobProfileName() != null)
                candidateProfile = currentUser.getJobProfileName().trim().toLowerCase();

            try {
                if (currentUser.getProfessionalDOs() != null && !currentUser.getProfessionalDOs().isEmpty()) {
                    long totalMs = 0;
                    long now = System.currentTimeMillis();
                    for (ProfessionalDO prof : currentUser.getProfessionalDOs()) {
                        long from = prof.getJoinedFrom() != null ? prof.getJoinedFrom() : 0;
                        long to = prof.getToDate() != null && prof.getToDate() > 0 ? prof.getToDate() : now;
                        if (to > from && from > 0) {
                            totalMs += (to - from);
                        }
                    }
                    candidateExp = (double) totalMs / (1000L * 60 * 60 * 24 * 365.25);
                }
            } catch (Exception ignored) {
            }
        } else {
            if (guestSkills != null) {
                for (String s : guestSkills) {
                    if (s != null && !s.trim().isEmpty()) candidateSkills.add(s.trim().toLowerCase());
                }
            }
            if (guestLocation != null && !guestLocation.trim().isEmpty()) {
                candidateCity = guestLocation.trim().toLowerCase();
            }
        }

        if (currentUser == null && candidateSkills.isEmpty() && candidateCity == null) {
            return new MatchResult(null, Collections.emptyList(), Collections.emptyList());
        }

        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();

        for (String reqSkill : jobSkills) {
            if (candidateSkills.contains(reqSkill.toLowerCase())) {
                matchedSkills.add(reqSkill);
            } else {
                missingSkills.add(reqSkill);
            }
        }

        double score = 0.0;
        if (!jobSkills.isEmpty()) {
            double skillRatio = (double) matchedSkills.size() / jobSkills.size();
            score += skillRatio * 50.0;
        } else if (!candidateSkills.isEmpty()) {
            score += 30.0;
        }

        if (candidateExp != null && candidateExp >= 0) {
            double minExp = jobDO.getExpRequired() != null ? jobDO.getExpRequired() : 0.0;
            double maxExp = jobDO.getMaxExp() != null ? jobDO.getMaxExp() : 99.0;
            if (candidateExp >= minExp && candidateExp <= maxExp) {
                score += 25.0;
            } else if (candidateExp >= minExp - 1.0 && candidateExp <= maxExp + 2.0) {
                score += 15.0;
            } else if (candidateExp >= minExp) {
                score += 10.0;
            }
        } else {
            score += 12.5;
        }

        if ("REMOTE".equalsIgnoreCase(jobDO.getWorkplaceType())) {
            score += 15.0;
        } else if (candidateCity != null && jobDO.getLocation() != null && jobDO.getLocation().toLowerCase().contains(candidateCity)) {
            score += 15.0;
        } else if (candidateCity == null) {
            score += 7.5;
        }

        if (candidateProfile != null && jobDO.getJobTitle() != null &&
                (jobDO.getJobTitle().toLowerCase().contains(candidateProfile) || candidateProfile.contains(jobDO.getJobTitle().toLowerCase()))) {
            score += 10.0;
        } else if (candidateProfile != null && jobDO.getJobStreams() != null && jobDO.getJobStreams().toLowerCase().contains(candidateProfile)) {
            score += 8.0;
        } else if (candidateProfile == null) {
            score += 5.0;
        }

        int finalScore = Math.max(0, Math.min(100, (int) Math.round(score)));
        return new MatchResult(finalScore, matchedSkills, missingSkills);
    }

    private JobResponseDTO stitchJobResponse(JobBaseDetailsDTO baseDTO, JobDO jobDO, UserDO currentUser) {
        if (baseDTO == null) {
            return toJobResponseDTO(jobDO, currentUser);
        }

        Boolean isBookmarked = null;
        Boolean hasApplied = null;
        String myAppId = null;
        String myAppStage = null;

        if (currentUser != null && currentUser.getUserId() != null) {
            JobBookmarkDO bm = bookmarkDAO.checkIsAlreadyBookmarked(currentUser.getUserId(), jobDO);
            isBookmarked = (bm != null);

            Optional<ApplyJobDO> appOpt = applyJobDAO.findByJobDO_JobIdAndJobAppliedBy_UserId(jobDO.getJobId(), currentUser.getUserId());
            if (appOpt.isPresent()) {
                hasApplied = true;
                myAppId = HashIdUtil.encode(HashIdUtil.IdType.APPLICATION, appOpt.get().getId());
                myAppStage = appOpt.get().getStage() != null ? appOpt.get().getStage().name() : null;
            } else {
                hasApplied = false;
            }
        }

        MatchResult matchResult = calculateMatchDetails(jobDO, currentUser, null, null);

        Long viewsForViewer = null;
        Integer applicantsForViewer = null;
        if (currentUser != null && baseDTO.getPosterUserId() != null) {
            boolean isOwner = currentUser.getUserId().equals(baseDTO.getPosterUserId());
            boolean isAdmin = currentUser.getUserRole() != null && currentUser.getUserRole().isAdmin();
            if (isOwner || isAdmin) {
                viewsForViewer = jobDO.getViewsCount();
                applicantsForViewer = (int) applyJobDAO.countByJobDO_JobId(jobDO.getJobId());
            }
        }

        return JobResponseDTO.builder()
                .jobId(baseDTO.getJobId())
                .jobTitle(baseDTO.getJobTitle())
                .companyName(baseDTO.getCompanyName())
                .description(baseDTO.getDescription())
                .roleAndResponsibility(baseDTO.getRoleAndResponsibility())
                .location(baseDTO.getLocation())
                .workplaceType(baseDTO.getWorkplaceType())
                .joiningType(baseDTO.getJoiningType())
                .offerPackage(baseDTO.getOfferPackage())
                .currency(baseDTO.getCurrency())
                .expRequired(baseDTO.getExpRequired())
                .maxExp(baseDTO.getMaxExp())
                .jobStreams(baseDTO.getJobStreams())
                .internalJobId(baseDTO.getInternalJobId())
                .deadline(baseDTO.getDeadline())
                .viewsCount(viewsForViewer)
                .status(baseDTO.getStatus())
                .remarks(baseDTO.getRemarks())
                .postDate(baseDTO.getPostDate())
                .createdAt(baseDTO.getCreatedAt())
                .updatedAt(baseDTO.getUpdatedAt())
                .skills(baseDTO.getSkills())
                .jobTypes(baseDTO.getJobTypes())
                .postedBy(baseDTO.getPostedBy())
                .applicantCount(applicantsForViewer)
                .isBookmarked(isBookmarked)
                .hasApplied(hasApplied)
                .myApplicationId(myAppId)
                .myApplicationStage(myAppStage)
                .matchScore(matchResult.score())
                .matchedSkills(matchResult.matchedSkills().isEmpty() ? null : matchResult.matchedSkills())
                .missingSkills(matchResult.missingSkills().isEmpty() ? null : matchResult.missingSkills())
                .build();
    }

    private JobResponseDTO toJobResponseDTO(JobDO jobDO, UserDO currentUser) {
        return toJobResponseDTO(jobDO, currentUser, null, null);
    }

    private JobResponseDTO toJobResponseDTO(JobDO jobDO, UserDO currentUser, List<String> guestSkills, String guestLocation) {
        String publicJobId = HashIdUtil.encode(HashIdUtil.IdType.JOB, jobDO.getJobId());

        List<String> skills = jobDO.getSkillSetDOs() != null
                ? jobDO.getSkillSetDOs().stream().map(SkillSetDO::getSkill).collect(Collectors.toList())
                : Collections.emptyList();

        List<String> jobTypes = jobDO.getJobType() != null
                ? jobDO.getJobType().stream().map(JobTypeDO::getJobType).collect(Collectors.toList())
                : Collections.emptyList();

        UserDO poster = jobDO.getUserDO();
        RecruiterSummaryDTO recruiterSummary = null;
        if (poster != null) {
            String avatarUrl = null;
            try {
                if (poster.getProfileImageUrl() != null && !poster.getProfileImageUrl().isEmpty()) {
                    avatarUrl = AWSS3Utils.getS3DownloadUrl(poster.getProfileImageUrl());
                }
            } catch (Exception ignored) {
            }

            String designation = poster.getJobProfileName();
            if ((designation == null || designation.trim().isEmpty())) {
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

        Boolean isBookmarked = null;
        Boolean hasApplied = null;
        String myAppId = null;
        String myAppStage = null;

        if (currentUser != null && currentUser.getUserId() != null) {
            JobBookmarkDO bm = bookmarkDAO.checkIsAlreadyBookmarked(currentUser.getUserId(), jobDO);
            isBookmarked = (bm != null);

            Optional<ApplyJobDO> appOpt = applyJobDAO.findByJobDO_JobIdAndJobAppliedBy_UserId(jobDO.getJobId(), currentUser.getUserId());
            if (appOpt.isPresent()) {
                hasApplied = true;
                myAppId = HashIdUtil.encode(HashIdUtil.IdType.APPLICATION, appOpt.get().getId());
                myAppStage = appOpt.get().getStage() != null ? appOpt.get().getStage().name() : null;
            } else {
                hasApplied = false;
            }
        }

        MatchResult matchResult = calculateMatchDetails(jobDO, currentUser, guestSkills, guestLocation);

        // Only post owner or Admin can view viewsCount and applicantCount
        Long viewsForViewer = null;
        Integer applicantsForViewer = null;
        if (currentUser != null && jobDO.getUserDO() != null) {
            boolean isOwner = currentUser.getUserId().equals(jobDO.getUserDO().getUserId());
            boolean isAdmin = currentUser.getUserRole() != null && currentUser.getUserRole().isAdmin();
            if (isOwner || isAdmin) {
                viewsForViewer = jobDO.getViewsCount();
                applicantsForViewer = (int) applyJobDAO.countByJobDO_JobId(jobDO.getJobId());
            }
        }

        return JobResponseDTO.builder()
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
                .viewsCount(viewsForViewer)
                .status(jobDO.getStatus())
                .remarks(jobDO.getRemarks())
                .postDate(jobDO.getPostDate())
                .createdAt(jobDO.getCreatedAt())
                .updatedAt(jobDO.getUpdatedAt())
                .skills(skills)
                .jobTypes(jobTypes)
                .postedBy(recruiterSummary)
                .applicantCount(applicantsForViewer)
                .isBookmarked(isBookmarked)
                .hasApplied(hasApplied)
                .myApplicationId(myAppId)
                .myApplicationStage(myAppStage)
                .matchScore(matchResult.score)
                .matchedSkills(matchResult.matchedSkills.isEmpty() ? null : matchResult.matchedSkills)
                .missingSkills(matchResult.missingSkills.isEmpty() ? null : matchResult.missingSkills)
                .build();
    }

    private AppliedJobResponseDTO toAppliedJobResponseDTO(ApplyJobDO applyDO) {
        String publicAppId = HashIdUtil.encode(HashIdUtil.IdType.APPLICATION, applyDO.getId());

        JobDO job = null;
        try {
            job = applyDO.getJobDO();
            if (job != null) {
                job.getJobTitle();
            }
        } catch (Exception ignored) {
            job = null;
        }

        String publicJobId = null;
        try {
            if (job != null) {
                publicJobId = HashIdUtil.encode(HashIdUtil.IdType.JOB, job.getJobId());
            }
        } catch (Exception ignored) {
            job = null;
        }

        String rawResume = applyDO.getResumePath();
        String resumeDownloadUrl = null;
        boolean hasResume = false;
        if (rawResume != null && !rawResume.trim().isEmpty()) {
            hasResume = true;
            rawResume = rawResume.trim();
            if (rawResume.startsWith("http://") || rawResume.startsWith("https://")) {
                resumeDownloadUrl = rawResume;
            } else {
                try {
                    resumeDownloadUrl = AWSS3Utils.getS3DownloadUrl(rawResume);
                } catch (Exception ignored) {
                }
            }
        }

        List<String> jobSkills = Collections.emptyList();
        List<String> jobTypes = Collections.emptyList();
        String recruiterName = null;
        String recruiterHeadline = null;
        String recruiterAvatar = null;
        Long applicantsCount = 0L;

        String jobTitle = "Deleted Job Posting";
        String companyName = null;
        String location = null;
        String workplaceType = null;
        String joiningType = null;
        String offerPackage = null;
        String currency = null;
        Double expRequired = null;
        Double maxExp = null;
        String jobStreams = null;
        String description = null;
        String roleAndResp = null;
        JobStatus jobStatus = JobStatus.DELETED;
        Long postDate = null;
        Long deadline = null;
        Long viewsCount = null;

        if (job != null) {
            try {
                jobTitle = job.getJobTitle();
                companyName = job.getCompanyName();
                location = job.getLocation();
                workplaceType = job.getWorkplaceType();
                joiningType = job.getJoiningType();
                offerPackage = job.getOfferPackage();
                currency = job.getCurrency();
                expRequired = job.getExpRequired();
                maxExp = job.getMaxExp();
                jobStreams = job.getJobStreams();
                description = job.getDescription();
                roleAndResp = job.getRoleAndResponsibility();
                jobStatus = job.getStatus();
                postDate = job.getPostDate();
                deadline = job.getDeadline();
                viewsCount = job.getViewsCount();
            } catch (Exception e) {
                job = null;
            }
        }

        if (job != null) {
            try {
                if (job.getSkillSetDOs() != null) {
                    jobSkills = job.getSkillSetDOs().stream()
                            .map(SkillSetDO::getSkill)
                            .filter(Objects::nonNull)
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .distinct()
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }

            try {
                if (job.getJobType() != null) {
                    jobTypes = job.getJobType().stream()
                            .map(JobTypeDO::getJobType)
                            .filter(Objects::nonNull)
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .distinct()
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }

            try {
                if (job.getUserDO() != null) {
                    recruiterName = job.getUserDO().getFullName();
                    recruiterHeadline = job.getUserDO().getJobProfileName();
                    if (job.getUserDO().getProfileImageUrl() != null && !job.getUserDO().getProfileImageUrl().isEmpty()) {
                        try {
                            recruiterAvatar = AWSS3Utils.getS3DownloadUrl(job.getUserDO().getProfileImageUrl());
                        } catch (Exception ignored) {
                        }
                    }
                }
            } catch (Exception ignored) {
            }

            try {
                applicantsCount = applyJobDAO.countByJobDO_JobId(job.getJobId());
            } catch (Exception ignored) {
            }
        }

        UserDO candidate = applyDO.getJobAppliedBy();
        String candidateId = candidate != null ? HashIdUtil.encode(HashIdUtil.IdType.USER, candidate.getUserId()) : null;
        String candidateName = candidate != null ? candidate.getFullName() : null;
        String candidateEmail = candidate != null ? candidate.getEmailAddress() : null;

        return AppliedJobResponseDTO.builder()
                .applicationId(publicAppId)
                .stage(applyDO.getStage())
                .active(applyDO.isStatus())
                .appliedDate(applyDO.getAppliedDate())
                .updatedAt(applyDO.getUpdatedAt())
                .message(applyDO.getMessageString())
                .hasResume(hasResume)
                .downloadUrl(resumeDownloadUrl)
                .resumeUrl(resumeDownloadUrl)
                .recruiterNotes(applyDO.getRecruiterNotes())
                .jobId(publicJobId)
                .jobTitle(jobTitle)
                .companyName(companyName)
                .location(location)
                .workplaceType(workplaceType)
                .joiningType(joiningType)
                .offerPackage(offerPackage)
                .currency(currency)
                .expRequired(expRequired)
                .maxExp(maxExp)
                .jobStreams(jobStreams)
                .description(description)
                .roleAndResponsibility(roleAndResp)
                .status(jobStatus)
                .postDate(postDate)
                .deadline(deadline)
                .viewsCount(viewsCount)
                .applicantsCount(applicantsCount)
                .skills(jobSkills)
                .jobTypes(jobTypes)
                .recruiterName(recruiterName)
                .recruiterHeadline(recruiterHeadline)
                .recruiterAvatar(recruiterAvatar)
                .candidateId(candidateId)
                .candidateName(candidateName)
                .candidateEmail(candidateEmail)
                .build();
    }

    private JobApplicantResponseDTO toJobApplicantResponseDTO(ApplyJobDO applyDO, Map<Long, List<String>> skillsByUser) {
        String publicAppId = HashIdUtil.encode(HashIdUtil.IdType.APPLICATION, applyDO.getId());

        UserDO candidate = applyDO.getJobAppliedBy();
        String candidateId = candidate != null ? HashIdUtil.encode(HashIdUtil.IdType.USER, candidate.getUserId()) : null;
        String candidateAvatar = null;
        if (candidate != null && candidate.getProfileImageUrl() != null && !candidate.getProfileImageUrl().isEmpty()) {
            try {
                candidateAvatar = AWSS3Utils.getS3DownloadUrl(candidate.getProfileImageUrl());
            } catch (Exception ignored) {
            }
        }

        String rawResume = applyDO.getResumePath();
        String resumeDownloadUrl = null;
        boolean hasResume = false;
        if (rawResume != null && !rawResume.trim().isEmpty()) {
            hasResume = true;
            rawResume = rawResume.trim();
            if (rawResume.startsWith("http://") || rawResume.startsWith("https://")) {
                resumeDownloadUrl = rawResume;
            } else {
                try {
                    resumeDownloadUrl = AWSS3Utils.getS3DownloadUrl(rawResume);
                } catch (Exception ignored) {
                }
            }
        }

        List<String> candidateSkills = Collections.emptyList();
        if (candidate != null && candidate.getUserId() != null && skillsByUser != null && skillsByUser.containsKey(candidate.getUserId())) {
            candidateSkills = skillsByUser.get(candidate.getUserId());
        }
        if ((candidateSkills == null || candidateSkills.isEmpty()) && candidate != null) {
            try {
                if (candidate.getSkillSetDOs() != null && !candidate.getSkillSetDOs().isEmpty()) {
                    candidateSkills = candidate.getSkillSetDOs().stream()
                            .map(SkillSetDO::getSkill)
                            .filter(Objects::nonNull)
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .distinct()
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }
        }
        if ((candidateSkills == null || candidateSkills.isEmpty()) && candidate != null && candidate.getUserId() != null && skillDAO != null) {
            try {
                List<Object[]> rows = skillDAO.findSkillsByUserIds(Collections.singletonList(candidate.getUserId()));
                if (rows != null && !rows.isEmpty()) {
                    candidateSkills = rows.stream()
                            .map(r -> (String) r[1])
                            .filter(Objects::nonNull)
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .distinct()
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }
        }

        return JobApplicantResponseDTO.builder()
                .applicationId(publicAppId)
                .candidateId(candidateId)
                .candidateName(candidate != null ? candidate.getFullName() : null)
                .candidateEmail(candidate != null ? candidate.getEmailAddress() : null)
                .candidatePhone(candidate != null ? candidate.getMobileNumber() : null)
                .candidateProfileImage(candidateAvatar)
                .candidateHeadline(candidate != null ? candidate.getJobProfileName() : null)
                .candidateAboutMe(candidate != null ? candidate.getAboutMe() : null)
                .candidateCity(candidate != null ? candidate.getCity() : null)
                .candidateState(candidate != null ? candidate.getState() : null)
                .candidateCountry(candidate != null ? candidate.getCountry() : null)
                .candidateGender(candidate != null ? candidate.getGender() : null)
                .skills(candidateSkills)
                .candidateSkills(candidateSkills)
                .downloadUrl(resumeDownloadUrl)
                .resumeUrl(resumeDownloadUrl)
                .hasResume(hasResume)
                .message(applyDO.getMessageString())
                .stage(applyDO.getStage())
                .appliedDate(applyDO.getAppliedDate())
                .updatedAt(applyDO.getUpdatedAt())
                .recruiterNotes(applyDO.getRecruiterNotes())
                .build();
    }

    // Helper: Map ApplyJobDO to JobApplicationResponseDTO
    private JobApplicationResponseDTO toJobApplicationResponseDTO(ApplyJobDO applyDO) {
        return toJobApplicationResponseDTO(applyDO, Collections.emptyMap());
    }

    private JobApplicationResponseDTO toJobApplicationResponseDTO(ApplyJobDO applyDO, Map<Long, List<String>> skillsByUser) {
        String publicAppId = HashIdUtil.encode(HashIdUtil.IdType.APPLICATION, applyDO.getId());
        String publicJobId = applyDO.getJobDO() != null ? HashIdUtil.encode(HashIdUtil.IdType.JOB, applyDO.getJobDO().getJobId()) : null;

        UserDO candidate = applyDO.getJobAppliedBy();
        String candidateId = candidate != null ? HashIdUtil.encode(HashIdUtil.IdType.USER, candidate.getUserId()) : null;
        String candidateAvatar = null;
        if (candidate != null && candidate.getProfileImageUrl() != null && !candidate.getProfileImageUrl().isEmpty()) {
            try {
                candidateAvatar = AWSS3Utils.getS3DownloadUrl(candidate.getProfileImageUrl());
            } catch (Exception ignored) {
            }
        }

        String rawResume = applyDO.getResumePath();
        String resumeDownloadUrl = null;
        boolean hasResume = false;
        if (rawResume != null && !rawResume.trim().isEmpty()) {
            hasResume = true;
            rawResume = rawResume.trim();
            if (rawResume.startsWith("http://") || rawResume.startsWith("https://")) {
                resumeDownloadUrl = rawResume;
            } else {
                try {
                    resumeDownloadUrl = AWSS3Utils.getS3DownloadUrl(rawResume);
                } catch (Exception ignored) {
                }
            }
        }

        List<String> candidateSkills = Collections.emptyList();
        if (candidate != null && candidate.getUserId() != null && skillsByUser != null && skillsByUser.containsKey(candidate.getUserId())) {
            candidateSkills = skillsByUser.get(candidate.getUserId());
        }
        if ((candidateSkills == null || candidateSkills.isEmpty()) && candidate != null) {
            try {
                if (candidate.getSkillSetDOs() != null && !candidate.getSkillSetDOs().isEmpty()) {
                    candidateSkills = candidate.getSkillSetDOs().stream()
                            .map(SkillSetDO::getSkill)
                            .filter(Objects::nonNull)
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .distinct()
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }
        }
        if ((candidateSkills == null || candidateSkills.isEmpty()) && candidate != null && candidate.getUserId() != null && skillDAO != null) {
            try {
                List<Object[]> rows = skillDAO.findSkillsByUserIds(Collections.singletonList(candidate.getUserId()));
                if (rows != null && !rows.isEmpty()) {
                    candidateSkills = rows.stream()
                            .map(r -> (String) r[1])
                            .filter(Objects::nonNull)
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .distinct()
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }
        }

        JobDO job = applyDO.getJobDO();

        return JobApplicationResponseDTO.builder()
                .applicationId(publicAppId)
                .jobId(publicJobId)
                .jobTitle(job != null ? job.getJobTitle() : null)
                .companyName(job != null ? job.getCompanyName() : null)
                .location(job != null ? job.getLocation() : null)
                .candidateId(candidateId)
                .candidateName(candidate != null ? candidate.getFullName() : null)
                .candidateEmail(candidate != null ? candidate.getEmailAddress() : null)
                .candidatePhone(candidate != null ? candidate.getMobileNumber() : null)
                .candidateProfileImage(candidateAvatar)
                .candidateHeadline(candidate != null ? candidate.getJobProfileName() : null)
                .candidateAboutMe(candidate != null ? candidate.getAboutMe() : null)
                .candidateCity(candidate != null ? candidate.getCity() : null)
                .candidateState(candidate != null ? candidate.getState() : null)
                .candidateCountry(candidate != null ? candidate.getCountry() : null)
                .candidateGender(candidate != null ? candidate.getGender() : null)
                .skills(candidateSkills)
                .candidateSkills(candidateSkills)
                .downloadUrl(resumeDownloadUrl)
                .resumeUrl(resumeDownloadUrl)
                .hasResume(hasResume)
                .message(applyDO.getMessageString())
                .stage(applyDO.getStage())
                .appliedDate(applyDO.getAppliedDate())
                .updatedAt(applyDO.getUpdatedAt())
                .recruiterNotes(applyDO.getRecruiterNotes())
                .build();
    }

    private Long parseJobId(String jobIdStr) {
        Long rawId = HashIdUtil.decodeOrParse(HashIdUtil.IdType.JOB, jobIdStr);
        if (rawId == null) {
            throw new ResourceNotFoundException("Invalid Job ID format: " + jobIdStr);
        }
        return rawId;
    }

    private Long parseApplicationId(String appIdStr) {
        Long rawId = HashIdUtil.decodeOrParse(HashIdUtil.IdType.APPLICATION, appIdStr);
        if (rawId == null) {
            throw new ResourceNotFoundException("Invalid Application ID format: " + appIdStr);
        }
        return rawId;
    }

    // Helper: Map Job entity to JobResponseDTO
    private record MatchResult(Integer score, List<String> matchedSkills, List<String> missingSkills) {
    }
}



