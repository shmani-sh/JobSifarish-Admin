package com.jobSifarish.testimonial.entity;

/**
 * Edit approval state of a testimonial. Same values as the user backend (JobSifarish
 * com.jobSifarish.review.entity.ReviewEditStatus); keep both in step.
 */
public enum ReviewEditStatus {
    /** Locked: no request, or an approved edit has been used. */
    NONE,
    /** The author asked to edit; waiting for staff. */
    REQUESTED,
    /** Staff approved; the author may edit once. */
    APPROVED,
    /** Staff rejected the last request; the author may ask again. */
    REJECTED
}
