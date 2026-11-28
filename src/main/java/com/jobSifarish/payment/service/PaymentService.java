package com.jobSifarish.payment.service;

import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.payment.dto.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface PaymentService {

    ResponseEntity<String> saveTransaction(HttpServletRequest request, String requestBody);

    ResponseEntity<String> updatePaymentStatus(HttpServletRequest request, String requestBody);

    default ResponseEntity<String> updateTransactionStatus(HttpServletRequest request, String requestBody) {
        return updatePaymentStatus(request, requestBody);
    }

    ResponseEntity<ApiResponse<PaymentOrderResponseDTO>> createPaymentOrder(CreatePaymentOrderRequestDTO request);

    ResponseEntity<ApiResponse<PaymentVerificationResponseDTO>> verifyPayment(VerifyPaymentRequestDTO request);

    ResponseEntity<ApiResponse<Void>> processRazorpayWebhook(String payload, String signature);

    ResponseEntity<String> getPaymentReceiveList(HttpServletRequest request, String requestBody);

    ResponseEntity<String> getPaymentDoneList(HttpServletRequest request, String requestBody);

    // --- Modern Mentorship & Payment APIs ---
    ResponseEntity<ApiResponse<MentorEarningsSummaryDTO>> getMentorEarningsSummary();

    ResponseEntity<ApiResponse<MentorEarningsSummaryDTO>> getMentorEarnings(String status, int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<List<MentorPaymentItemDTO>>> getMentorPaymentHistory(String status, int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<MentorPaymentItemDTO>> getMentorPaymentDetails(String identifier);

    ResponseEntity<ApiResponse<List<LearnerPaymentItemDTO>>> getLearnerPaymentHistory(int pageNo, int noOfRecords);

    ResponseEntity<ApiResponse<LearnerPaymentItemDTO>> getLearnerPaymentDetails(String identifier);
}
