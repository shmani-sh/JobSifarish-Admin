package com.jobSifarish.service;

import com.jobSifarish.job.dto.*;
import org.springframework.data.domain.Page;

public interface JobModerationService {

    Page<JobSummaryDTO> getJobs(String query, String status, String location, String company,
                                int pageNo, int noOfRecords);

    JobDetailDTO getJobDetail(String jobId);

    Page<JobApplicantItemDTO> getJobApplicants(String jobId, int pageNo, int noOfRecords);

    Page<PlatformJobApplicationDTO> getPlatformApplications(String query, String stage, int pageNo, int noOfRecords);

    JobDetailDTO updateJobStatus(String jobId, JobStatusUpdateDTO request);

    Page<JobReportItemDTO> getJobReports(String status, String jobId, String query, int pageNo, int noOfRecords);

    JobReportItemDTO getJobReport(String reportId);

    JobReportItemDTO decideJobReport(String reportId, JobReportDecisionRequestDTO request);
}
