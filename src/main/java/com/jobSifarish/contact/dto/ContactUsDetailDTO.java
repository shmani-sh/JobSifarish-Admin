package com.jobSifarish.contact.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContactUsDetailDTO {

    private Long inquiryId;
    private String fullName;
    private String emailAddress;
    private String contactNo;
    private String subject;
    private String query;
    private Long createTime;
    private boolean replied;
    private long replyCount;
    private List<ContactUsReplyDTO> replies;
}
