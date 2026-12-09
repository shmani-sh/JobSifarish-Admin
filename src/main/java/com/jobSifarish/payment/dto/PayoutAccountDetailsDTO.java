package com.jobSifarish.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Full, unmasked payout details of one account. Only returned by the audited admin reveal. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayoutAccountDetailsDTO {

    private Long accountId;
    private Long mentorUserId;
    private String mentorName;
    private String accountHolderName;
    private String bankRegisteredName;
    private String payoutMode;
    private String bankAccountNumber;
    private String ifscCode;
    private String upiId;
    private String panNumber;
    private Long revealedAt;
}
