package com.jobSifarish.service;

import com.jobSifarish.message.dto.AdminMessageDTO;
import org.springframework.data.domain.Page;

public interface MessageAuditService {

    Page<AdminMessageDTO> getMessages(String conversationId, String userA, String userB,
                                      String reason, String caseReference,
                                      int pageNo, int noOfRecords);
}
