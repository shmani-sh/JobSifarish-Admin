package com.jobSifarish.payment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A payout account as support sees it: the mentor's view (numbers still masked) plus what support needs to
 * decide on it, including whether the bank's registered holder name matches the mentor's profile.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminPayoutAccountDTO {

    @JsonUnwrapped
    private MentorPayoutAccountResponseDTO account;

    private Long mentorUserId;
    private String mentorName;
    private String mentorEmail;

    /** Name the bank returned when the account was validated; null when the bank was not asked or did not say. */
    private String bankRegisteredName;

    /** Whether that name matches the mentor's profile name (null when there is no bank name to compare). */
    private Boolean bankNameMatchesProfile;

    private Long verifiedAt;

    /**
     * Unmasked bank number, UPI ID and PAN. Only populated when support opens an unverified account for approval;
     * lists and verified accounts leave it out.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private PayoutAccountDetailsDTO fullDetails;
}
