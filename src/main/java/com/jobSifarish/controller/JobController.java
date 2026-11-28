package com.jobSifarish.controller;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.job.dto.JobApplicantItemDTO;
import com.jobSifarish.job.dto.JobDetailDTO;
import com.jobSifarish.job.dto.JobStatusUpdateDTO;
import com.jobSifarish.job.dto.JobSummaryDTO;
import com.jobSifarish.service.JobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/jobs")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Tag(name = "Jobs & Moderation", description = "Admin operations to inspect all jobs across the platform, review applicants, and suspend/flag spam postings")
public class JobController {

    private final JobService jobService;

    @Operation(summary = "List all platform jobs", description = "Paginated list of all jobs posted on JobSifarish with search query, location, company, and status filters")
    @GetMapping
    public ResponseEntity<ApiResponse<List<JobSummaryDTO>>> getJobs(
            @Parameter(description = "Keyword search matching job title, company name, or location")
            @RequestParam(required = false) String query,
            @Parameter(description = "Job status: ALL, ACTIVE, FLAGGED, SUSPENDED, CLOSED, DELETED")
            @RequestParam(defaultValue = "ALL") String status,
            @Parameter(description = "Location filter")
            @RequestParam(required = false) String location,
            @Parameter(description = "Company filter")
            @RequestParam(required = false) String company,
            @Parameter(description = "1-based page number")
            @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "Records per page")
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return jobService.getJobs(query, status, location, company, pageNo, noOfRecords);
    }

    @Operation(summary = "Get full job details", description = "360° inspection of job requirements, company, recruiter profile, and metrics")
    @GetMapping("/{jobId}")
    public ResponseEntity<ApiResponse<JobDetailDTO>> getJobDetail(
            @Parameter(description = "Job ID (HashID or numeric sequence)")
            @PathVariable String jobId) {
        return jobService.getJobDetail(jobId);
    }

    @Operation(summary = "Get applicants for a job", description = "Paginated list of all candidates who applied to this job posting")
    @GetMapping("/{jobId}/applicants")
    public ResponseEntity<ApiResponse<List<JobApplicantItemDTO>>> getJobApplicants(
            @Parameter(description = "Job ID (HashID or numeric sequence)")
            @PathVariable String jobId,
            @Parameter(description = "1-based page number")
            @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "Records per page")
            @RequestParam(defaultValue = "10") int noOfRecords) {
        return jobService.getJobApplicants(jobId, pageNo, noOfRecords);
    }

    @Operation(summary = "Update job moderation status", description = "Admin flags, suspends, restores, or closes a job posting")
    @PatchMapping("/{jobId}/status")
    public ResponseEntity<ApiResponse<JobDetailDTO>> updateJobStatus(
            @Parameter(description = "Job ID (HashID or numeric sequence)")
            @PathVariable String jobId,
            @Valid @RequestBody JobStatusUpdateDTO request) {
        return jobService.updateJobStatus(jobId, request);
    }
}