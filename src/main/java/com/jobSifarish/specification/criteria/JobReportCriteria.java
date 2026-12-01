package com.jobSifarish.specification.criteria;

/** Filters for reports raised against job postings. {@code jobId} is the decoded numeric id. */
public record JobReportCriteria(String status, Long jobId, String keyword) {

    public JobReportCriteria {
        status = CriteriaValues.code(status);
        keyword = CriteriaValues.text(keyword);
    }
}
