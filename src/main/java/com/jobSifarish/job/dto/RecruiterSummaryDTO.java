package com.jobSifarish.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecruiterSummaryDTO {
    private String userId; // 36-char masked
    private String fullName;
    private String name;
    private String emailAddress;
    private String profileImageUrl;
    private String designation;
    private String jobProfileName;
    private String companyName;
}
