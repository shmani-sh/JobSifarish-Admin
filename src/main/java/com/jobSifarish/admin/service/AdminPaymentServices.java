package com.jobSifarish.admin.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface AdminPaymentServices {

    ResponseEntity<String> getPaymentList(String requestBody);

    ResponseEntity<String> saveTransaction(HttpServletRequest request, String requestBody);

    ResponseEntity<String> updateTransactionStatus(HttpServletRequest request, String requestBody);

    ResponseEntity<ApiResponse<CommissionRateDTO>> getCommissionRate();

    ResponseEntity<ApiResponse<CommissionRateDTO>> updateCommissionRate(CommissionRateDTO request);

    ResponseEntity<ApiResponse<MentorCommissionDTO>> getMentorCommission(String mentorUserId);

    ResponseEntity<ApiResponse<MentorCommissionDTO>> updateMentorCommission(String mentorUserId, UpdateMentorCommissionRequestDTO request);

    ResponseEntity<ApiResponse<AdminPaymentOverviewDTO>> getPaymentOverview();

    ResponseEntity<ApiResponse<PayoutBatchResultDTO>> processEligiblePayouts();

    ResponseEntity<ApiResponse<MentorPaymentItemDTO>> disburseSinglePayout(Long paymentId);

    ResponseEntity<ApiResponse<List<DisputedPaymentItemDTO>>> getDisputedPayments(int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<String>> resolveDispute(Long paymentId, DisputeResolutionRequestDTO request);
}
