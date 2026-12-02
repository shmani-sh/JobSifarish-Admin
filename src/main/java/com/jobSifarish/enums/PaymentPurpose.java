package com.jobSifarish.enums;

public enum PaymentPurpose {
    LIVE_SESSION("Live Consultation / Mentorship Session"),
    RESUME_UNLOCK("Candidate Resume Unlock Fee"),
    SUBSCRIPTION("Premium Membership / Subscription"),
    REFERRAL_BOUNTY("Job Referral Reward / Bounty"),
    MENTOR_PENALTY_SETTLEMENT("Mentor Pending Penalty & Gateway Dues Settlement");

    private final String description;

    PaymentPurpose(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
