package com.jobSifarish.dto.response;

import lombok.*;
import org.springframework.data.domain.Page;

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

    /** Paging block for a Spring Data page (the API's page numbers are 1-based). */
    public static PageMetadata from(Page<?> page) {
        return PageMetadata.builder()
                .pageNo(page.getNumber() + 1)
                .noOfRecords(page.getSize())
                .totalPages(page.getTotalPages())
                .totalRecords(page.getTotalElements())
                .build();
    }
}
