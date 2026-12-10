package com.jobSifarish.audit;

/** What kind of record an audited action touched. */
public enum AuditTarget {
    USER,
    ADMIN_ACCOUNT,
    MENTOR_VERIFICATION,
    SESSION,
    PAYMENT,
    PLATFORM_SETTING,
    USER_REPORT,
    MENTOR_WALLET,
    CANCELLATION_STRIKE,
    JOB,
    JOB_REPORT,
    CONVERSATION,
    CONTACT_US,
    TESTIMONIAL
}
