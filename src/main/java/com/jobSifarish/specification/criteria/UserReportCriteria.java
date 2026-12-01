package com.jobSifarish.specification.criteria;

/** Filters for reports raised against users. */
public record UserReportCriteria(String keyword, String status, String reportType) {

    public UserReportCriteria {
        keyword = CriteriaValues.text(keyword);
        status = CriteriaValues.code(status);
        reportType = CriteriaValues.code(reportType);
    }
}
