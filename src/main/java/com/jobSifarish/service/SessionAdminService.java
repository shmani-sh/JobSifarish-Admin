package com.jobSifarish.service;

import com.jobSifarish.session.dto.PlatformSessionSummaryDTO;
import com.jobSifarish.session.dto.SessionStatusUpdateDTO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.user.entity.UserDO;
import org.springframework.data.domain.Page;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public interface SessionAdminService {

    Set<SessionStatus> OPEN_STATUSES = EnumSet.of(
            SessionStatus.REQUESTED, SessionStatus.ACCEPTED, SessionStatus.CONFIRMED, SessionStatus.RESCHEDULE_REQUESTED);

    record CancellationSummary(int cancelledSessions, int refundsIssued, List<String> refundIssues) {
    }

    Page<PlatformSessionSummaryDTO> getSessions(String query, String status, int pageNo, int noOfRecords);

    PlatformSessionSummaryDTO getSessionDetail(String sessionId);

    PlatformSessionSummaryDTO updateSessionStatus(String sessionId, SessionStatusUpdateDTO request);

    CancellationSummary cancelUpcomingSessions(UserDO user, boolean onlyHostedByUser, String reason);
}
