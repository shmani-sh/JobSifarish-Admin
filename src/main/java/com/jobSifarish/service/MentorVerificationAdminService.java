package com.jobSifarish.service;

import com.jobSifarish.dto.MentorVerificationDecisionRequestDTO;
import com.jobSifarish.dto.MentorVerificationItemDTO;
import org.springframework.data.domain.Page;

public interface MentorVerificationAdminService {

    String PENDING = "PENDING";
    String APPROVED = "APPROVED";
    String REJECTED = "REJECTED";
    String REVOKED = "REVOKED";

    Page<MentorVerificationItemDTO> list(String query, String status, int pageNo, int noOfRecords);

    MentorVerificationItemDTO getByRequestId(String requestId);

    MentorVerificationItemDTO getByUser(String userIdOrEmail);

    MentorVerificationItemDTO decide(String requestId, MentorVerificationDecisionRequestDTO request);

    MentorVerificationItemDTO revoke(String requestId, String remarks);
}
