package com.jobSifarish.specification.criteria;

import com.jobSifarish.session.enums.SessionStatus;

/**
 * Filters for the session list. {@code disputedOnly} is the virtual "DISPUTED" filter, derived from the
 * payment's dispute state because sessions have no disputed status of their own.
 */
public record SessionCriteria(String keyword, SessionStatus status, boolean disputedOnly) {

    public SessionCriteria {
        keyword = CriteriaValues.text(keyword);
    }
}
