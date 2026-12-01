package com.jobSifarish.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

/** One row of the unified dispute queue, whatever the source (user report, job report, session payment). */
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DisputeItemDTO {
    /** USER_REPORT, JOB_REPORT or SESSION_PAYMENT */
    private String type;
    /** Id to use with the detail/decision endpoint of that type */
    private String id;
    private String title;
    private String raisedByName;
    private String raisedByEmail;
    private String againstName;
    private String againstEmail;
    private String reason;
    /** OPEN or CLOSED */
    private String queueStatus;
    /** Status as stored by the source (ACTIVE, RESOLVED, RAISED, ...) */
    private String sourceStatus;
    private Long raisedAt;
    private Double amount;
    /** Where the admin UI opens/decides this item */
    private String detailEndpoint;
    private String decisionEndpoint;
}
