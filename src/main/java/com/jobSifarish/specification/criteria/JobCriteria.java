package com.jobSifarish.specification.criteria;

import com.jobSifarish.enums.JobStatus;

/** Filters for the job posting list. */
public record JobCriteria(String keyword, JobStatus status, String location, String company) {

    public JobCriteria {
        keyword = CriteriaValues.text(keyword);
        location = CriteriaValues.text(location);
        company = CriteriaValues.text(company);
    }
}
