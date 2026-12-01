package com.jobSifarish.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** One rule for turning the API's 1-based {@code pageNo} / {@code noOfRecords} into a {@link Pageable}. */
public final class Paging {

    public static final int MAX_PAGE_SIZE = 100;

    private Paging() {
    }

    /**
     * @param pageNo      1-based page number from the request (values below 1 mean the first page)
     * @param noOfRecords requested page size; outside 1..{@value #MAX_PAGE_SIZE} falls back to {@code defaultSize}
     */
    public static Pageable of(int pageNo, int noOfRecords, int defaultSize, Sort sort) {
        int page = Math.max(1, pageNo);
        int size = (noOfRecords < 1 || noOfRecords > MAX_PAGE_SIZE) ? defaultSize : noOfRecords;
        return PageRequest.of(page - 1, size, sort == null ? Sort.unsorted() : sort);
    }
}
