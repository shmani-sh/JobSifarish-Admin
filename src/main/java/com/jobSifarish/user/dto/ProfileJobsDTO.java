package com.jobSifarish.user.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileJobsDTO {
    private int appliedJobsCount;
    private int postedJobsCount;
}
