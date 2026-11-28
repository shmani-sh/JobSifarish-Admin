package com.jobSifarish.session.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.SessionDisputeRequestDTO;
import com.jobSifarish.payment.dto.SessionDisputeResponseDTO;
import com.jobSifarish.session.dto.*;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.dto.ProfileSessionDTO;
import com.jobSifarish.user.dto.SessionPricingRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface LiveSessionService {

    ResponseEntity<ApiResponse<SessionItemDTO>> bookSession(BookSessionRequest request);

    ResponseEntity<ApiResponse<SessionItemDTO>> updateSession(String sessionId, UpdateSessionRequest request);

    ResponseEntity<ApiResponse<SessionItemDTO>> updateSessionStatus(String sessionId, SessionStatusUpdateRequest request);

    ResponseEntity<ApiResponse<SessionPaymentOrderDTO>> createPaymentOrder(String sessionId);

    ResponseEntity<ApiResponse<SessionItemDTO>> verifyPayment(String sessionId, VerifySessionPaymentRequest request);

    ResponseEntity<ApiResponse<List<SessionItemDTO>>> getBookedSessions(int pageNo, int noOfRecords, SessionStatus status);

    ResponseEntity<ApiResponse<List<SessionItemDTO>>> getHostedSessions(int pageNo, int noOfRecords, SessionStatus status);

    ResponseEntity<ApiResponse<SessionItemDTO>> getSessionDetails(String sessionId);

    ResponseEntity<ApiResponse<SessionItemDTO>> updateMeetingUrl(String sessionId, String meetingUrl);

    ResponseEntity<ApiResponse<ProfileSessionDTO>> toggleAvailability();

    ResponseEntity<ApiResponse<ProfileSessionDTO>> updateRate(SessionPricingRequest request);

    ResponseEntity<ApiResponse<SessionItemDTO>> reviewSession(String sessionId, SessionReviewRequest request);

    ResponseEntity<ApiResponse<Void>> processRazorpayWebhook(String payload, String signature);

    ResponseEntity<ApiResponse<SessionItemDTO>> requestReschedule(String sessionId, RescheduleSessionRequest request);

    ResponseEntity<ApiResponse<SessionItemDTO>> acceptReschedule(String sessionId);

    ResponseEntity<ApiResponse<SessionItemDTO>> rejectReschedule(String sessionId, String reason);

    ResponseEntity<byte[]> downloadCalendarInvite(String sessionId);

    ResponseEntity<ApiResponse<List<SessionUserDTO>>> getSessionCandidates(String search);

    ResponseEntity<ApiResponse<SessionDisputeResponseDTO>> raiseSessionDispute(String sessionId, SessionDisputeRequestDTO request);
}
