package com.jobSifarish.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.session.dto.PlatformSessionSummaryDTO;
import com.jobSifarish.session.dto.SessionStatusUpdateDTO;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface SessionService {

    ResponseEntity<ApiResponse<List<PlatformSessionSummaryDTO>>> getSessions(
            String query, String status, int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> getSessionDetail(String sessionId);

    ResponseEntity<ApiResponse<PlatformSessionSummaryDTO>> updateSessionStatus(
            String sessionId, SessionStatusUpdateDTO request);
}