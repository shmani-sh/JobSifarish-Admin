package com.jobSifarish.contact.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContactUsReplyDTO {

    private Long replyId;
    private String replyMessage;
    private Long replyTime;
}
