package com.jobSifarish.service;

import com.jobSifarish.dto.MentorVerificationDecisionRequestDTO;
import com.jobSifarish.dto.MentorVerificationItemDTO;
import com.jobSifarish.dto.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface AdminMentorVerificationService {

    ResponseEntity<ApiResponse<List<MentorVerificationItemDTO>>> getMentorVerifications(
            String query,
            String status,
            int pageNo,
            int noOfRecords);

    ResponseEntity<ApiResponse<MentorVerificationItemDTO>> getMentorVerificationDetail(String identifier);

    ResponseEntity<ApiResponse<MentorVerificationItemDTO>> decideMentorVerification(
            String identifier,
            MentorVerificationDecisionRequestDTO request,
            HttpServletRequest httpServletRequest);
}
