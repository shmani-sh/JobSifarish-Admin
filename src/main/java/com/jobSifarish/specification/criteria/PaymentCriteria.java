package com.jobSifarish.specification.criteria;

import com.jobSifarish.payment.enums.DisputeStatus;
import com.jobSifarish.payment.enums.EscrowStatus;

/** Filters for the payment transaction list. Statuses are already parsed by the service. */
public record PaymentCriteria(EscrowStatus escrowStatus, DisputeStatus disputeStatus, String keyword) {

    public PaymentCriteria {
        keyword = CriteriaValues.text(keyword);
    }
}
