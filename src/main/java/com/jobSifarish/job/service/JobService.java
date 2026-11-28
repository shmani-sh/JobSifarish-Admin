package com.jobSifarish.job.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.enums.JobStatus;
import com.jobSifarish.job.dto.*;

import java.util.List;
import java.util.Map;

/**
 * Enterprise service contract for Job Postings, Faceted Criteria Search,
 * ATS Recruitment Pipeline, Applications, Bookmarks, and Trust & Safety Moderation.
 */
public interface JobService {

    // ==========================================
    // 1. JOB POSTINGS & LIFECYCLE
    // ==========================================

    ApiResponse<JobResponseDTO> postJob(JobRequest request);

    ApiResponse<JobResponseDTO> updateJob(String jobId, JobRequest request);

    ApiResponse<Void> deleteJob(String jobId);

    ApiResponse<JobResponseDTO> updateJobStatus(String jobId, JobStatus status);

    ApiResponse<JobResponseDTO> updateJobStatus(String jobId, JobStatus status, String remarks);

    ApiResponse<JobResponseDTO> getJobById(String jobId);

    ApiResponse<List<JobResponseDTO>> searchJobs(JobSearchFilterDTO filter);

    ApiResponse<List<JobResponseDTO>> getSuggestedJobs(String location, List<String> skills, int pageNo, int noOfRecords);

    ApiResponse<List<JobResponseDTO>> getMyPostedJobs(int pageNo, int noOfRecords, JobStatus status);

    // ==========================================
    // 2. APPLICATIONS & ATS CANDIDATE PIPELINE
    // ==========================================

    ApiResponse<JobApplicationResponseDTO> applyJob(String jobId, JobApplicationRequestDTO request);

    ApiResponse<JobApplicationResponseDTO> updateCandidateApplication(String applicationId, UpdateJobApplicationRequestDTO request);

    /**
     * Generates a fresh, pre-signed S3 download URL for an application's resume.
     * Note: While downloadUrl is already embedded directly in the applicant details response
     * (GET /api/job/{jobId}/applicants) and applied jobs response (GET /api/job/applied), S3 pre-signed
     * URLs have a finite expiration time (TTL). This dedicated endpoint allows clients to request a fresh
     * download URL on demand if the recruiter's page has been idle, without re-fetching the entire list.
     */
    ApiResponse<Map<String, String>> getApplicationResumeUrl(String applicationId);

    ApiResponse<Void> withdrawApplication(String applicationId);

    ApiResponse<List<AppliedJobResponseDTO>> getMyAppliedJobs();

    ApiResponse<List<AppliedJobResponseDTO>> getMyAppliedJobs(Integer pageNo, Integer noOfRecords);

    ApiResponse<List<AppliedJobResponseDTO>> getAllPlatformAppliedJobs(Integer pageNo, Integer noOfRecords);

    ApiResponse<List<JobApplicantResponseDTO>> getJobApplicants(String jobId);

    ApiResponse<JobApplicationResponseDTO> updateApplicantStage(String applicationId, ApplicantStageUpdateRequestDTO request);

    ApiResponse<JobApplicationResponseDTO> updateApplicantNotes(String applicationId, ApplicantNotesUpdateRequestDTO request);

    // ==========================================
    // 3. BOOKMARKS
    // ==========================================

    ApiResponse<Boolean> toggleBookmark(String jobId);

    ApiResponse<List<JobResponseDTO>> getBookmarkedJobs(int pageNo, int noOfRecords);

    // ==========================================
    // 4. TRUST & SAFETY / MODERATION REPORTS
    // ==========================================

    ApiResponse<Void> reportJob(String jobId, JobReportRequestDTO request);

    ApiResponse<List<JobReportResponseDTO>> getJobReports(String jobId, int pageNo, int noOfRecords);

    ApiResponse<List<JobReportResponseDTO>> getMyReportedJobs(int pageNo, int noOfRecords);

    ApiResponse<List<JobReportResponseDTO>> getAllPlatformJobReports(int pageNo, int noOfRecords);
}
