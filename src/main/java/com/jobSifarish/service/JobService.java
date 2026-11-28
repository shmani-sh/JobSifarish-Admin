package com.jobSifarish.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.job.dto.JobApplicantItemDTO;
import com.jobSifarish.job.dto.JobDetailDTO;
import com.jobSifarish.job.dto.JobStatusUpdateDTO;
import com.jobSifarish.job.dto.JobSummaryDTO;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface JobService {

    ResponseEntity<ApiResponse<List<JobSummaryDTO>>> getJobs(
            String query, String status, String location, String company, int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<JobDetailDTO>> getJobDetail(String jobId);

    ResponseEntity<ApiResponse<List<JobApplicantItemDTO>>> getJobApplicants(String jobId, int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<JobDetailDTO>> updateJobStatus(String jobId, JobStatusUpdateDTO request);
}