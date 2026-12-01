package com.jobSifarish.specification.criteria;

/** Filters for mentor verification requests. */
public record MentorRequestCriteria(String keyword, String status) {

    public MentorRequestCriteria {
        keyword = CriteriaValues.text(keyword);
        status = CriteriaValues.code(status);
    }
}
