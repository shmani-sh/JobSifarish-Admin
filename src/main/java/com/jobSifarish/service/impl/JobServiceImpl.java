package com.jobSifarish.service.impl;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.job.dto.JobApplicantItemDTO;
import com.jobSifarish.job.dto.JobDetailDTO;
import com.jobSifarish.job.dto.JobStatusUpdateDTO;
import com.jobSifarish.job.dto.JobSummaryDTO;
import com.jobSifarish.job.entity.ApplyJobDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.service.JobService;
import com.jobSifarish.util.HashIdUtil;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobServiceImpl implements JobService {

    private final JobDAO jobDAO;
    private final ApplyJobDAO applyJobDAO;

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<JobSummaryDTO>>> getJobs(
            String query, String status, String location, String company, int pageNo, int noOfRecords) {
        try {
            int page = Math.max(0, pageNo - 1);
            int size = (noOfRecords < 1 || noOfRecords > 100) ? 10 : noOfRecords;
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "postDate"));

            Specification<JobDO> spec = (root, q, cb) -> {
                List<Predicate> predicates = new ArrayList<>();
                if (query != null && !query.trim().isEmpty()) {
                    String pattern = "%" + query.trim().toLowerCase() + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("jobTitle")), pattern),
                            cb.like(cb.lower(root.get("companyName")), pattern),
                            cb.like(cb.lower(root.get("location")), pattern)
                    ));
                }
                if (status != null && !status.equalsIgnoreCase("ALL")) {
                    try {
                        predicates.add(cb.equal(root.get("status"), JobStatus.valueOf(status.toUpperCase())));
                    } catch (Exception ignored) {
                    }
                }
                if (location != null && !location.trim().isEmpty()) {
                    predicates.add(cb.like(cb.lower(root.get("location")), "%" + location.trim().toLowerCase() + "%"));
                }
                if (company != null && !company.trim().isEmpty()) {
                    predicates.add(cb.like(cb.lower(root.get("companyName")), "%" + company.trim().toLowerCase() + "%"));
                }
                return cb.and(predicates.toArray(new Predicate[0]));
            };

            Page<JobDO> jobPage = jobDAO.findAll(spec, pageable);
            List<JobSummaryDTO> items = jobPage.getContent().stream()
                    .map(this::mapToSummary)
                    .collect(Collectors.toList());

            PageMetadata pageMeta = PageMetadata.builder()
                    .pageNo(pageNo)
                    .noOfRecords(size)
                    .totalRecords(jobPage.getTotalElements())
                    .totalPages(jobPage.getTotalPages())
                    .build();

            return ResponseEntity.ok(ApiResponse.success(200, "Jobs fetched successfully", items, pageMeta));
        } catch (Exception e) {
            log.error("Error fetching jobs: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error fetching jobs: " + e.getMessage()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<JobDetailDTO>> getJobDetail(String jobId) {
        try {
            Long numericId = HashIdUtil.decodeOrParse(jobId);
            if (numericId == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid Job ID format"));
            }
            JobDO job = jobDAO.findById(numericId).orElse(null);
            if (job == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Job not found"));
            }
            return ResponseEntity.ok(ApiResponse.success(200, "Job details retrieved successfully", mapToDetail(job)));
        } catch (Exception e) {
            log.error("Error retrieving job {}: ", jobId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error retrieving job: " + e.getMessage()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<JobApplicantItemDTO>>> getJobApplicants(String jobId, int pageNo, int noOfRecords) {
        try {
            Long numericId = HashIdUtil.decodeOrParse(jobId);
            if (numericId == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid Job ID format"));
            }
            int page = Math.max(0, pageNo - 1);
            int size = (noOfRecords < 1 || noOfRecords > 100) ? 10 : noOfRecords;
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "appliedDate"));

            Page<ApplyJobDO> appPage = applyJobDAO.findByJobDO_JobIdOrderByAppliedDateDesc(numericId, pageable);
            List<JobApplicantItemDTO> items = appPage.getContent().stream()
                    .map(this::mapToApplicant)
                    .collect(Collectors.toList());

            PageMetadata pageMeta = PageMetadata.builder()
                    .pageNo(pageNo)
                    .noOfRecords(size)
                    .totalRecords(appPage.getTotalElements())
                    .totalPages(appPage.getTotalPages())
                    .build();

            return ResponseEntity.ok(ApiResponse.success(200, "Applicants retrieved successfully", items, pageMeta));
        } catch (Exception e) {
            log.error("Error retrieving applicants for job {}: ", jobId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error retrieving applicants: " + e.getMessage()));
        }
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<JobDetailDTO>> updateJobStatus(String jobId, JobStatusUpdateDTO request) {
        try {
            Long numericId = HashIdUtil.decodeOrParse(jobId);
            if (numericId == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid Job ID format"));
            }
            JobDO job = jobDAO.findById(numericId).orElse(null);
            if (job == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(404, "Job not found"));
            }

            JobStatus targetStatus = JobStatus.valueOf(request.getStatus().toUpperCase());
            job.setStatus(targetStatus);
            jobDAO.save(job);

            log.info("Job {} status updated to {} by admin. Remarks: {}", jobId, targetStatus, request.getRemarks());
            return ResponseEntity.ok(ApiResponse.success(200, "Job status updated successfully to " + targetStatus, mapToDetail(job)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, "Invalid status: " + request.getStatus()));
        } catch (Exception e) {
            log.error("Error updating job {}: ", jobId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error updating job: " + e.getMessage()));
        }
    }

    private JobSummaryDTO mapToSummary(JobDO job) {
        int appCount = job.getApplyJobDOList() != null ? job.getApplyJobDOList().size() : 0;
        int repCount = job.getReportDOList() != null ? job.getReportDOList().size() : 0;
        List<String> skills = job.getSkillSetDOs() != null
                ? job.getSkillSetDOs().stream().map(s -> s.getSkill()).collect(Collectors.toList())
                : Collections.emptyList();

        return JobSummaryDTO.builder()
                .jobId(HashIdUtil.encode(job.getJobId()))
                .jobTitle(job.getJobTitle())
                .companyName(job.getCompanyName())
                .location(job.getLocation())
                .experience((job.getExpRequired() != null ? job.getExpRequired() : 0.0) + "-" + (job.getMaxExp() != null ? job.getMaxExp() : 0.0) + " Yrs")
                .status(job.getStatus() != null ? job.getStatus().name() : "ACTIVE")
                .postDate(job.getPostDate())
                .postedByUserId(job.getUserDO() != null ? HashIdUtil.encode(job.getUserDO().getUserId()) : null)
                .postedByUserName(job.getUserDO() != null ? job.getUserDO().getFullName() : null)
                .postedByUserEmail(job.getUserDO() != null ? job.getUserDO().getEmailAddress() : null)
                .applicationsCount(appCount)
                .reportsCount(repCount)
                .skills(skills)
                .build();
    }

    private JobDetailDTO mapToDetail(JobDO job) {
        int appCount = job.getApplyJobDOList() != null ? job.getApplyJobDOList().size() : 0;
        int repCount = job.getReportDOList() != null ? job.getReportDOList().size() : 0;
        List<String> skills = job.getSkillSetDOs() != null
                ? job.getSkillSetDOs().stream().map(s -> s.getSkill()).collect(Collectors.toList())
                : Collections.emptyList();
        List<String> jobTypes = job.getJobType() != null
                ? job.getJobType().stream().map(jt -> jt.getJobType()).collect(Collectors.toList())
                : Collections.emptyList();

        return JobDetailDTO.builder()
                .jobId(HashIdUtil.encode(job.getJobId()))
                .jobTitle(job.getJobTitle())
                .companyName(job.getCompanyName())
                .location(job.getLocation())
                .experience((job.getExpRequired() != null ? job.getExpRequired() : 0.0) + "-" + (job.getMaxExp() != null ? job.getMaxExp() : 0.0) + " Yrs")
                .description(job.getDescription())
                .roleAndResponsibility(job.getRoleAndResponsibility())
                .status(job.getStatus() != null ? job.getStatus().name() : "ACTIVE")
                .postDate(job.getPostDate())
                .postedByUserId(job.getUserDO() != null ? HashIdUtil.encode(job.getUserDO().getUserId()) : null)
                .postedByUserName(job.getUserDO() != null ? job.getUserDO().getFullName() : null)
                .postedByUserEmail(job.getUserDO() != null ? job.getUserDO().getEmailAddress() : null)
                .companyLogoUrl(null)
                .skills(skills)
                .jobTypes(jobTypes)
                .applicationsCount(appCount)
                .reportsCount(repCount)
                .build();
    }

    private JobApplicantItemDTO mapToApplicant(ApplyJobDO apply) {
        return JobApplicantItemDTO.builder()
                .applyId(HashIdUtil.encode(apply.getId()))
                .candidateUserId(apply.getJobAppliedBy() != null ? HashIdUtil.encode(apply.getJobAppliedBy().getUserId()) : null)
                .candidateFullName(apply.getJobAppliedBy() != null ? apply.getJobAppliedBy().getFullName() : null)
                .candidateEmail(apply.getJobAppliedBy() != null ? apply.getJobAppliedBy().getEmailAddress() : null)
                .candidatePhone(apply.getJobAppliedBy() != null ? apply.getJobAppliedBy().getMobileNumber() : null)
                .candidateHeadline(apply.getJobAppliedBy() != null ? apply.getJobAppliedBy().getJobProfileName() : null)
                .currentStage(apply.getStage() != null ? apply.getStage().name() : "APPLIED")
                .appliedDate(apply.getAppliedDate())
                .resumeUrl(apply.getResumePath())
                .recruiterNotes(apply.getRecruiterNotes())
                .build();
    }
}
