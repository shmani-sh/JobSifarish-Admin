package com.jobSifarish.job.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchFilterDTO {

    private String query; // text search on title, company, description, role, stream
    private String location;
    private String workplaceType; // "REMOTE", "HYBRID", "ON_SITE"
    private String jobStream;
    private List<String> jobTypes;
    private List<String> skills;
    private Double minExp;
    private Double maxExp;

    @Builder.Default
    private int pageNo = 1; // 1-based pagination

    @Builder.Default
    private int noOfRecords = 10;

    @Builder.Default
    private String sortBy = "postDate";

    @Builder.Default
    private String sortOrder = "DESC";
}
