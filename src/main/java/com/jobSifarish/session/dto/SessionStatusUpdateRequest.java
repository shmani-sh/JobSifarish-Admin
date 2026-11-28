package com.jobSifarish.session.dto;

import com.jobSifarish.session.enums.SessionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionStatusUpdateRequest {

    @NotNull(message = "Status action is required (ACCEPTED, REJECTED, CANCELLED, COMPLETED)")
    @Schema(description = "Target status or action verb: ACCEPTED, REJECTED, CANCELLED, COMPLETED (or ACCEPT, REJECT, CANCEL, COMPLETE)", example = "ACCEPTED")
    private SessionStatus status;

    @Schema(description = "Optional reason when rejecting or cancelling a session", example = "Schedule conflict")
    private String reason;

    @Schema(description = "Optional custom Google Meet URL if provided by expert during acceptance", example = "https://meet.google.com/abc-defg-hij")
    private String googleMeetUrl;

    public void setStatus(String statusStr) {
        this.status = SessionStatus.fromString(statusStr);
    }

    public void setStatus(SessionStatus status) {
        this.status = status;
    }
}
