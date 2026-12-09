package com.jobSifarish.service.impl;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dao.projection.IdCount;
import com.jobSifarish.enums.ApplicationStage;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.job.dao.JobReportDAO;
import com.jobSifarish.job.dto.*;
import com.jobSifarish.job.entity.ApplyJobDO;
import com.jobSifarish.job.entity.JobDO;
import com.jobSifarish.job.entity.JobReportDO;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.service.JobModerationService;
import com.jobSifarish.specification.ApplyJobSpecifications;
import com.jobSifarish.specification.JobReportSpecifications;
import com.jobSifarish.specification.JobSpecifications;
import com.jobSifarish.specification.criteria.JobCriteria;
import com.jobSifarish.specification.criteria.JobReportCriteria;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Job posting moderation and job-report handling (job reports were not reviewable before). */
@Service
@RequiredArgsConstructor
public class JobModerationServiceImpl implements JobModerationService {

    private final JobDAO jobDAO;
    private final ApplyJobDAO applyJobDAO;
    private final JobReportDAO jobReportDAO;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;
    private final NotificationEventPublisher notifications;

    // ------------------------------------------------------------------ jobs

    @Override
    @Transactional(readOnly = true)
    public Page<JobSummaryDTO> getJobs(String query, String status, String location, String company,
                                       int pageNo, int noOfRecords) {
        Pageable pageable = page(pageNo, noOfRecords, Sort.by(Sort.Direction.DESC, "postDate"));
        JobCriteria criteria = new JobCriteria(query, parseJobStatus(status, true), location, company);
        Page<JobDO> result = jobDAO.findAll(JobSpecifications.matching(criteria), pageable);

        List<Long> ids = result.getContent().stream().map(JobDO::getJobId).toList();
        Map<Long, Long> applications = ids.isEmpty() ? Map.of() : IdCount.toMap(applyJobDAO.countByJobIds(ids));
        Map<Long, Long> reports = ids.isEmpty() ? Map.of() : IdCount.toMap(jobReportDAO.countByJobIds(ids));

        return result.map(job -> JobSummaryDTO.builder()
                .jobId(HashIdUtil.encode(job.getJobId()))
                .jobTitle(job.getJobTitle())
                .companyName(job.getCompanyName())
                .location(job.getLocation())
                .experience(experience(job))
                .status(job.getStatus() != null ? job.getStatus().name() : JobStatus.ACTIVE.name())
                .postDate(job.getPostDate())
                .postedByUserId(job.getUserDO() != null ? HashIdUtil.encode(job.getUserDO().getUserId()) : null)
                .postedByUserName(job.getUserDO() != null ? job.getUserDO().getFullName() : null)
                .postedByUserEmail(job.getUserDO() != null ? job.getUserDO().getEmailAddress() : null)
                .applicationsCount(applications.getOrDefault(job.getJobId(), 0L).intValue())
                .reportsCount(reports.getOrDefault(job.getJobId(), 0L).intValue())
                .flaggedReason(job.getRemarks())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public JobDetailDTO getJobDetail(String jobId) {
        return toDetail(loadJob(jobId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobApplicantItemDTO> getJobApplicants(String jobId, int pageNo, int noOfRecords) {
        JobDO job = loadJob(jobId);
        Pageable pageable = page(pageNo, noOfRecords, Sort.unsorted());
        Page<ApplyJobDO> result = applyJobDAO.findByJobDO_JobIdOrderByAppliedDateDesc(job.getJobId(), pageable);
        return result.map(a -> {
            UserDO c = a.getJobAppliedBy();
            return JobApplicantItemDTO.builder()
                    .applyId(HashIdUtil.encode(a.getId()))
                    .candidateUserId(c != null ? HashIdUtil.encode(c.getUserId()) : null)
                    .candidateFullName(c != null ? c.getFullName() : null)
                    .candidateEmail(c != null ? c.getEmailAddress() : null)
                    .candidatePhone(c != null ? c.getMobileNumber() : null)
                    .candidateHeadline(c != null ? c.getJobProfileName() : null)
                    .currentStage(a.getStage() != null ? a.getStage().name() : "APPLIED")
                    .appliedDate(a.getAppliedDate())
                    .resumeUrl(a.getResumePath())
                    .recruiterNotes(a.getRecruiterNotes())
                    .build();
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PlatformJobApplicationDTO> getPlatformApplications(String query, String stage, int pageNo, int noOfRecords) {
        ApplicationStage parsedStage = parseApplicationStage(stage);
        Pageable pageable = Paging.of(pageNo, noOfRecords, 20,
                Sort.by(Sort.Direction.DESC, "appliedDate").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<ApplyJobDO> result = applyJobDAO.findAll(
                ApplyJobSpecifications.matching(query, parsedStage),
                pageable);
        return result.map(a -> {
            JobDO job = a.getJobDO();
            UserDO c = a.getJobAppliedBy();
            return PlatformJobApplicationDTO.builder()
                    .applyId(HashIdUtil.encode(a.getId()))
                    .jobId(job != null ? HashIdUtil.encode(job.getJobId()) : null)
                    .jobTitle(job != null ? job.getJobTitle() : null)
                    .companyName(job != null ? job.getCompanyName() : null)
                    .location(job != null ? job.getLocation() : null)
                    .jobStatus(job != null && job.getStatus() != null ? job.getStatus().name() : null)
                    .candidateUserId(c != null ? HashIdUtil.encode(c.getUserId()) : null)
                    .candidateFullName(c != null ? c.getFullName() : null)
                    .candidateEmail(c != null ? c.getEmailAddress() : null)
                    .candidatePhone(c != null ? c.getMobileNumber() : null)
                    .candidateHeadline(c != null ? c.getJobProfileName() : null)
                    .currentStage(a.getStage().name())
                    .appliedDate(a.getAppliedDate())
                    .updatedAt(a.getUpdatedAt())
                    .resumeUrl(a.getResumePath())
                    .coverMessage(a.getMessageString())
                    .recruiterNotes(a.getRecruiterNotes())
                    .build();
        });
    }

    @Override
    @Transactional
    public JobDetailDTO updateJobStatus(String jobId, JobStatusUpdateDTO request) {
        JobDO job = loadJob(jobId);
        JobStatus target = parseJobStatus(request.getStatus(), false);
        String remarks = request.getRemarks().trim();
        JobStatus previous = job.getStatus();
        if (previous == target) {
            throw BusinessException.conflict("Job is already " + target);
        }
        applyJobStatus(job, target, remarks);
        audit.record("JOB_STATUS_" + target.name(), AuditTarget.JOB, job.getJobId(),
                AdminAuditService.snapshot("status", previous), AdminAuditService.snapshot("status", target), remarks);
        return toDetail(job);
    }

    // ------------------------------------------------------------------ job reports

    private static final Set<String> ALLOWED_REPORT_STATUSES = Set.of("ACTIVE", "RESOLVED", "DISMISSED");

    @Override
    @Transactional(readOnly = true)
    public Page<JobReportItemDTO> getJobReports(String status, String jobId, String query, int pageNo, int noOfRecords) {
        String normalizedStatus = parseReportStatus(status);
        Pageable pageable = page(pageNo, noOfRecords, Sort.by(Sort.Direction.DESC, "reportedTime"));
        Long jobFilter = notBlank(jobId) ? HashIdUtil.decodeOrParse(jobId.trim()) : null;
        if (notBlank(jobId) && jobFilter == null) {
            throw BusinessException.badRequest("Invalid job id: " + jobId);
        }
        JobReportCriteria criteria = new JobReportCriteria(normalizedStatus, jobFilter, query);
        return jobReportDAO.findAll(JobReportSpecifications.matching(criteria), pageable).map(this::toReportItem);
    }

    private static String parseReportStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        String upper = status.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_REPORT_STATUSES.contains(upper)) {
            throw BusinessException.badRequest("Invalid job report status '" + status + "'. Allowed: ALL, ACTIVE, RESOLVED, DISMISSED");
        }
        return upper;
    }

    @Override
    @Transactional(readOnly = true)
    public JobReportItemDTO getJobReport(String reportId) {
        return toReportItem(loadReport(reportId));
    }

    @Override
    @Transactional
    public JobReportItemDTO decideJobReport(String reportId, JobReportDecisionRequestDTO request) {
        String decision = request.getDecision().trim().toUpperCase(Locale.ROOT);
        String remarks = request.getAdminRemarks().trim();
        JobReportDO report = loadReport(reportId);
        if (!"ACTIVE".equalsIgnoreCase(report.getStatus())) {
            throw BusinessException.conflict("Only ACTIVE job reports can be decided (current: " + report.getStatus() + ")");
        }
        JobDO job = report.getJobDO();
        if ((decision.equals("CLOSE_JOB") || decision.equals("REMOVE_JOB")) && job == null) {
            throw BusinessException.conflict("The reported job no longer exists");
        }
        AdminUserModel admin = currentAdmin.get();

        String action;
        switch (decision) {
            case "DISMISS" -> action = "DISMISSED";
            case "RESOLVE" -> action = "RESOLVED";
            case "CLOSE_JOB" -> {
                action = "JOB_CLOSED";
                if (job.getStatus() != JobStatus.CLOSED) applyJobStatus(job, JobStatus.CLOSED, remarks);
            }
            case "REMOVE_JOB" -> {
                action = "JOB_REMOVED";
                if (job.getStatus() != JobStatus.DELETED) applyJobStatus(job, JobStatus.DELETED, remarks);
            }
            default -> throw BusinessException.badRequest("Unsupported decision: " + decision);
        }

        // closing/removing the job settles every other open report on it too
        List<JobReportDO> toClose = new ArrayList<>(List.of(report));
        if (job != null && (action.equals("JOB_CLOSED") || action.equals("JOB_REMOVED"))) {
            jobReportDAO.findActiveByJobId(job.getJobId()).stream()
                    .filter(r -> !r.getJobReportId().equals(report.getJobReportId()))
                    .forEach(toClose::add);
        }
        long now = System.currentTimeMillis();
        for (JobReportDO r : toClose) {
            r.setStatus("DISMISSED".equals(action) ? "DISMISSED" : "RESOLVED");
            r.setResolutionAction(action);
            r.setResolutionRemarks(remarks);
            r.setResolvedBy(admin.getEmailAddress());
            r.setResolvedTime(now);
            audit.record("JOB_REPORT_" + decision, AuditTarget.JOB_REPORT, r.getJobReportId(),
                    AdminAuditService.snapshot("status", "ACTIVE"), AdminAuditService.snapshot("status", r.getStatus(), "action", action), remarks);
            if (r.getJobReportedBy() != null) {
                notifications.publish(null, r.getJobReportedBy(), NotificationType.SYSTEM_ALERT, r.getJobReportId(),
                        "Your report on a job posting was reviewed. Outcome: " + action.toLowerCase(Locale.ROOT).replace('_', ' ') + ".");
            }
        }
        jobReportDAO.saveAll(toClose);
        return toReportItem(report);
    }

    // ------------------------------------------------------------------ helpers

    private void applyJobStatus(JobDO job, JobStatus target, String remarks) {
        job.setStatus(target);
        job.setRemarks(remarks);
        job.setUpdatedAt(System.currentTimeMillis());
        jobDAO.save(job);
        if (job.getUserDO() != null && (target == JobStatus.CLOSED || target == JobStatus.DELETED)) {
            notifications.publish(null, job.getUserDO(), NotificationType.SYSTEM_ALERT, job.getJobId(),
                    "Your job posting \"" + job.getJobTitle() + "\" was " + (target == JobStatus.DELETED ? "removed" : "closed")
                            + " by the JobSifarish moderation team. Reason: " + remarks);
        }
    }

    private JobDetailDTO toDetail(JobDO job) {
        return JobDetailDTO.builder()
                .jobId(HashIdUtil.encode(job.getJobId()))
                .jobTitle(job.getJobTitle())
                .companyName(job.getCompanyName())
                .location(job.getLocation())
                .experience(experience(job))
                .description(job.getDescription())
                .roleAndResponsibility(job.getRoleAndResponsibility())
                .status(job.getStatus() != null ? job.getStatus().name() : JobStatus.ACTIVE.name())
                .postDate(job.getPostDate())
                .postedByUserId(job.getUserDO() != null ? HashIdUtil.encode(job.getUserDO().getUserId()) : null)
                .postedByUserName(job.getUserDO() != null ? job.getUserDO().getFullName() : null)
                .postedByUserEmail(job.getUserDO() != null ? job.getUserDO().getEmailAddress() : null)
                .skills(job.getSkillSetDOs() == null ? List.of() : job.getSkillSetDOs().stream().map(s -> s.getSkill()).toList())
                .jobTypes(job.getJobType() == null ? List.of() : job.getJobType().stream().map(t -> t.getJobType()).toList())
                .applicationsCount((int) applyJobDAO.countByJobDO_JobId(job.getJobId()))
                .reportsCount(IdCount.toMap(jobReportDAO.countByJobIds(List.of(job.getJobId()))).getOrDefault(job.getJobId(), 0L).intValue())
                .flaggedReason(job.getRemarks())
                .flaggedTime(job.getUpdatedAt())
                .build();
    }

    private JobReportItemDTO toReportItem(JobReportDO r) {
        JobDO job = r.getJobDO();
        UserDO poster = job != null ? job.getUserDO() : null;
        UserDO reporter = r.getJobReportedBy();
        return JobReportItemDTO.builder()
                .jobReportId(HashIdUtil.encode(r.getJobReportId()))
                .jobId(job != null ? HashIdUtil.encode(job.getJobId()) : null)
                .jobTitle(job != null ? job.getJobTitle() : null)
                .companyName(job != null ? job.getCompanyName() : null)
                .jobStatus(job != null && job.getStatus() != null ? job.getStatus().name() : null)
                .postedByUserId(poster != null ? HashIdUtil.encode(poster.getUserId()) : null)
                .postedByName(poster != null ? poster.getFullName() : null)
                .postedByEmail(poster != null ? poster.getEmailAddress() : null)
                .reportedByUserId(reporter != null ? HashIdUtil.encode(reporter.getUserId()) : null)
                .reportedByName(reporter != null ? reporter.getFullName() : null)
                .reportedByEmail(reporter != null ? reporter.getEmailAddress() : null)
                .comments(r.getComments())
                .reportedTime(r.getReportedTime())
                .status(r.getStatus())
                .resolutionAction(r.getResolutionAction())
                .resolutionRemarks(r.getResolutionRemarks())
                .resolvedBy(r.getResolvedBy())
                .resolvedTime(r.getResolvedTime())
                .build();
    }

    private JobDO loadJob(String jobId) {
        Long id = HashIdUtil.decodeOrParse(jobId == null ? null : jobId.trim());
        if (id == null) throw BusinessException.badRequest("Invalid job id: " + jobId);
        return jobDAO.findById(id).orElseThrow(() -> BusinessException.notFound("Job not found"));
    }

    private JobReportDO loadReport(String reportId) {
        Long id = HashIdUtil.decodeOrParse(reportId == null ? null : reportId.trim());
        if (id == null) throw BusinessException.badRequest("Invalid job report id: " + reportId);
        return jobReportDAO.findById(id).orElseThrow(() -> BusinessException.notFound("Job report not found"));
    }

    private static JobStatus parseJobStatus(String value, boolean allowAll) {
        if (value == null || value.isBlank() || (allowAll && "ALL".equalsIgnoreCase(value.trim()))) {
            if (allowAll) return null;
            throw BusinessException.badRequest("Status is required");
        }
        try {
            return JobStatus.fromString(value);
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("Invalid job status '" + value + "'. Allowed: "
                    + (allowAll ? "ALL, " : "") + Arrays.toString(JobStatus.values()));
        }
    }

    private static ApplicationStage parseApplicationStage(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return ApplicationStage.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("Invalid application stage '" + value + "'. Allowed: ALL, "
                    + Arrays.toString(ApplicationStage.values()));
        }
    }

    private static String experience(JobDO job) {
        return (job.getExpRequired() != null ? job.getExpRequired() : 0.0) + "-" + (job.getMaxExp() != null ? job.getMaxExp() : 0.0) + " Yrs";
    }

    private static Pageable page(int pageNo, int noOfRecords, Sort sort) {
        return Paging.of(pageNo, noOfRecords, 10, sort);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
