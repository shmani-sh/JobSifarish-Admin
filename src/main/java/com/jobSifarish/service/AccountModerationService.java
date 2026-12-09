package com.jobSifarish.service;

import com.jobSifarish.user.entity.UserDO;

public interface AccountModerationService {

    SessionAdminService.CancellationSummary block(UserDO target, String reason, String auditAction);

    void unblock(UserDO target, String reason);

    SessionAdminService.CancellationSummary softDelete(UserDO target, String reason);

    void restore(UserDO target, String reason);
}
