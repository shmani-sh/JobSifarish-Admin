package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.job.dto.*;
import com.jobSifarish.service.JobModerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.jobSifarish.security.annotation.admin.IsStaff;
import com.jobSifarish.security.annotation.admin.IsSupport;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Jobs & Moderation", description = "Inspect all jobs and applicants, moderate postings, and review job reports")
public class JobController {

    private final JobModerationService jobService;

    @Operation(summary = "List all platform jobs", description = "Status filter: ALL, ACTIVE, CLOSED, ARCHIVED, DELETED (unknown values return 400)")
    @GetMapping("/jobs")
    @IsSupport
    public ResponseEntity<ApiResponse<List<JobSummaryDTO>>> getJobs(
            @Parameter(description = "Keyword matching title, company or location") @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String company,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Jobs fetched successfully",
                jobService.getJobs(query, status, location, company, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get full job details")
    @GetMapping("/jobs/{jobId}")
    @IsSupport
    public ResponseEntity<ApiResponse<JobDetailDTO>> getJobDetail(@PathVariable String jobId) {
        return ResponseEntity.ok(ApiResponse.success("Job details retrieved", jobService.getJobDetail(jobId)));
    }

    @Operation(summary = "Get applicants for a job")
    @GetMapping("/jobs/{jobId}/applicants")
    @IsSupport
    public ResponseEntity<ApiResponse<List<JobApplicantItemDTO>>> getJobApplicants(
            @PathVariable String jobId,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Applicants retrieved successfully", jobService.getJobApplicants(jobId, pageNo, noOfRecords)));
    }

    @Operation(summary = "List all platform job applications",
            description = "Platform-wide job applications ordered newest first. Stage filter: ALL or any ApplicationStage (APPLIED, REVIEWING, SHORTLISTED, REFERRED, INTERVIEW_SCHEDULED, OFFERED, HIRED, REJECTED, WITHDRAWN).")
    @GetMapping("/jobs/applications")
    @IsSupport
    public ResponseEntity<ApiResponse<List<PlatformJobApplicationDTO>>> getPlatformApplications(
            @Parameter(description = "Keyword matching candidate name/email, job title, or company name")
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "ALL") String stage,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Platform job applications retrieved",
                jobService.getPlatformApplications(query, stage, pageNo, noOfRecords)));
    }

    @Operation(summary = "Change a job's moderation status", description = "ACTIVE, CLOSED, ARCHIVED or DELETED; remarks required and shown to the poster")
    @PatchMapping("/jobs/{jobId}/status")
    @IsStaff
    public ResponseEntity<ApiResponse<JobDetailDTO>> updateJobStatus(
            @PathVariable String jobId,
            @Valid @RequestBody JobStatusUpdateDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Job status updated", jobService.updateJobStatus(jobId, request)));
    }

    @Operation(summary = "List job reports", description = "Status: ALL, ACTIVE, RESOLVED, DISMISSED. Optional jobId filter.")
    @GetMapping("/job-reports")
    @IsSupport
    public ResponseEntity<ApiResponse<List<JobReportItemDTO>>> getJobReports(
            @RequestParam(defaultValue = "ACTIVE") String status,
            @RequestParam(required = false) String jobId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return ResponseEntity.ok(ApiResponse.page("Job reports retrieved", jobService.getJobReports(status, jobId, query, pageNo, noOfRecords)));
    }

    @Operation(summary = "Get one job report")
    @GetMapping("/job-reports/{reportId}")
    @IsSupport
    public ResponseEntity<ApiResponse<JobReportItemDTO>> getJobReport(@PathVariable String reportId) {
        return ResponseEntity.ok(ApiResponse.success("Job report retrieved", jobService.getJobReport(reportId)));
    }

    @Operation(summary = "Decide an ACTIVE job report", description = "DISMISS, RESOLVE, CLOSE_JOB or REMOVE_JOB (also settles other open reports on that job)")
    @PatchMapping("/job-reports/{reportId}/decision")
    @IsStaff
    public ResponseEntity<ApiResponse<JobReportItemDTO>> decideJobReport(
            @PathVariable String reportId,
            @Valid @RequestBody JobReportDecisionRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success("Job report decided", jobService.decideJobReport(reportId, request)));
    }
}
