package com.jobSifarish.security;

import com.jobSifarish.security.role.Role;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Rules for actions taken by staff on accounts:
 * <ul>
 *   <li>nobody can block, delete, demote or edit the role of their own account;</li>
 *   <li>moderators can only act on regular accounts, never on admins/moderators;</li>
 *   <li>the last active ADMIN can never be blocked, deleted or demoted (no lock-out).</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class StaffGuard {

    private final UserDAO userDAO;

    public void assertCanModerate(UserDO actor, UserDO target) {
        if (actor == null || target == null) {
            throw BusinessException.badRequest("Actor and target accounts are required");
        }
        if (Objects.equals(actor.getUserId(), target.getUserId())) {
            throw BusinessException.forbidden("You cannot perform this action on your own account");
        }
        if (CurrentAdmin.isStaff(target.getUserRole()) && actor.getUserRole() != Role.ADMIN) {
            throw BusinessException.forbidden("Only an administrator can act on staff accounts");
        }
    }

    /** Call before an action that removes ADMIN power from {@code target} (block, delete, demote). */
    public void assertNotLastActiveAdmin(UserDO target) {
        if (target.getUserRole() != Role.ADMIN || target.isUserBlocked() || target.isDeleted()) {
            return;
        }
        if (userDAO.countActiveByRole(Role.ADMIN) <= 1) {
            throw BusinessException.conflict("This is the last active administrator account and cannot be removed or demoted");
        }
    }
}
