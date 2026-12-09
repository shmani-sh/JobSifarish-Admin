package com.jobSifarish.security;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Rules for actions taken by internal staff on accounts:
 * <ul>
 *   <li>nobody can block, delete, demote or edit the role of their own account;</li>
 *   <li>non-ADMIN staff can only act on regular platform accounts, never on internal staff accounts;</li>
 *   <li>the last active ADMIN in {@code public.admin_user_model} can never be blocked, deleted or demoted.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class StaffGuard {

    private final AdminUserDAO adminUserDAO;
    private final UserDAO userDAO;

    public void assertCanModerate(AdminUserModel actor, UserDO target) {
        if (actor == null || target == null) {
            throw BusinessException.badRequest("Actor and target accounts are required");
        }
        if (actor.getEmailAddress() != null && target.getEmailAddress() != null
                && actor.getEmailAddress().equalsIgnoreCase(target.getEmailAddress())) {
            throw BusinessException.forbidden("You cannot perform this action on your own account");
        }
        if (CurrentAdmin.isStaff(target.getUserRole()) && actor.getRole() != AdminRole.ADMIN) {
            throw BusinessException.forbidden("Only an administrator can act on staff accounts");
        }
    }

    public void assertCanModerate(AdminUserModel actor, AdminUserModel target) {
        if (actor == null || target == null) {
            throw BusinessException.badRequest("Actor and target accounts are required");
        }
        if (Objects.equals(actor.getAdminId(), target.getAdminId())) {
            throw BusinessException.forbidden("You cannot perform this action on your own account");
        }
        if (actor.getRole() != AdminRole.ADMIN) {
            throw BusinessException.forbidden("Only an administrator can act on staff accounts");
        }
    }

    /** Call before an action that removes ADMIN power from {@code target} (block, delete, demote). */
    public void assertNotLastActiveAdmin(AdminUserModel target) {
        if (target == null || target.getRole() != AdminRole.ADMIN || target.isUserBlocked() || target.isDeleted() || !target.isActive()) {
            return;
        }
        if (adminUserDAO.countActiveByRole(AdminRole.ADMIN) <= 1) {
            throw BusinessException.conflict("This is the last active administrator account and cannot be removed or demoted");
        }
    }

    /** Legacy guard when checking a customer UserDO row that still holds a legacy ADMIN role. */
    public void assertNotLastActiveAdmin(UserDO target) {
        if (target == null || target.getUserRole() != Role.ADMIN || target.isUserBlocked() || target.isDeleted()) {
            return;
        }
        if (adminUserDAO.countActiveByRole(AdminRole.ADMIN) == 0 && userDAO.countActiveByRole(Role.ADMIN) <= 1) {
            throw BusinessException.conflict("This is the last active administrator account and cannot be removed or demoted");
        }
    }
}
