package com.jobSifarish.util;

import com.jobSifarish.exception.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** One rule for validating and turning the API's 1-based {@code pageNo} / {@code noOfRecords} into a {@link Pageable}. */
public final class Paging {

    public static final int MAX_PAGE_SIZE = 100;

    private Paging() {
    }

    /**
     * @param pageNo      1-based page number from the request (must be >= 1)
     * @param noOfRecords requested page size (must be between 1 and {@value #MAX_PAGE_SIZE})
     */
    public static Pageable of(int pageNo, int noOfRecords, int defaultSize, Sort sort) {
        if (pageNo < 1) {
            throw BusinessException.badRequest("pageNo must be >= 1");
        }
        if (noOfRecords < 1 || noOfRecords > MAX_PAGE_SIZE) {
            throw BusinessException.badRequest("noOfRecords must be between 1 and " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(pageNo - 1, noOfRecords, sort == null ? Sort.unsorted() : sort);
    }
}
