package com.jobSifarish.contact.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonInclude;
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

    /** Only on the reply response: true when the reply email reached the mail server, false when it did not. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean emailSent;
}
