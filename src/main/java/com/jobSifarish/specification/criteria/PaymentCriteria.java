package com.jobSifarish.specification.criteria;

import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;
import com.jobSifarish.payment.report.PaymentOutcome;

import java.util.Set;

/**
 * Filters for the payment transaction list and the payments CSV. Statuses are already parsed by the service;
 * null or empty means "any".
 *
 * @param paidFrom      payment time from (epoch millis, inclusive)
 * @param paidTo        payment time to (epoch millis, inclusive)
 * @param mentorUserId  only this mentor's payments
 * @param learnerUserId only this learner's payments
 * @param gateway       only this gateway (e.g. CASHFREE)
 * @param outcomes      only payments with at least one of these outcomes (cancelled, refunded...)
 */
public record PaymentCriteria(EscrowStatus escrowStatus, DisputeStatus disputeStatus, String keyword,
                              Long paidFrom, Long paidTo, Long mentorUserId, Long learnerUserId, String gateway,
                              Set<PaymentOutcome> outcomes) {

    public PaymentCriteria {
        keyword = CriteriaValues.text(keyword);
        gateway = CriteriaValues.code(gateway);
        outcomes = outcomes == null ? Set.of() : Set.copyOf(outcomes);
    }

    public PaymentCriteria(EscrowStatus escrowStatus, DisputeStatus disputeStatus, String keyword) {
        this(escrowStatus, disputeStatus, keyword, null, null, null, null, null, null);
    }

    /** The same filters for one mentor or one learner (the other one is kept). */
    public PaymentCriteria forPerson(Long mentorId, Long learnerId) {
        return new PaymentCriteria(escrowStatus, disputeStatus, keyword, paidFrom, paidTo,
                mentorId != null ? mentorId : mentorUserId, learnerId != null ? learnerId : learnerUserId, gateway, outcomes);
    }
}
