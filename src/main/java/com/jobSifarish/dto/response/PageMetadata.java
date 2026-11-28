package com.jobSifarish.dto.response;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageMetadata {
    private int pageNo;
    private int noOfRecords;
    private int totalPages;
    private long totalRecords;
}