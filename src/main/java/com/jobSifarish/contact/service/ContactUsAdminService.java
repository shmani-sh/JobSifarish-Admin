package com.jobSifarish.contact.service;

import com.jobSifarish.contact.dto.ContactUsDetailDTO;
import com.jobSifarish.contact.dto.ContactUsReplyRequestDTO;
import com.jobSifarish.contact.dto.ContactUsSummaryDTO;
import org.springframework.data.domain.Page;

public interface ContactUsAdminService {

    Page<ContactUsSummaryDTO> listInquiries(String query, Boolean replied, int pageNo, int noOfRecords);

    ContactUsDetailDTO getInquiry(Long inquiryId);

    ContactUsDetailDTO replyToInquiry(Long inquiryId, ContactUsReplyRequestDTO request);
}
