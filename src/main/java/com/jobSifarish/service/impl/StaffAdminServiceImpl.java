package com.jobSifarish.service.impl;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminEducationDetailModel;
import com.jobSifarish.admin.entity.AdminProfessionalDetailModel;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.admin.service.AdminRefreshTokenService;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dto.*;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.StaffGuard;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.service.StaffAdminService;
import com.jobSifarish.specification.SpecificationSupport;
import com.jobSifarish.user.dto.EducationDTO;
import com.jobSifarish.user.dto.ExperienceDTO;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class StaffAdminServiceImpl implements StaffAdminService {

    private final AdminUserDAO adminUserDAO;
    private final AdminRefreshTokenService adminRefreshTokenService;
    private final StaffGuard staffGuard;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;

    @Override
    @Transactional(readOnly = true)
    public Page<UserSummaryDTO> listStaff(String query, String role, String status, String sortBy, String sortDir,
                                          int pageNo, int noOfRecords) {
        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sortField = switch (sortBy == null ? "" : sortBy.toLowerCase(Locale.ROOT)) {
            case "fullname", "name" -> "fullName";
            case "email" -> "emailAddress";
            case "role" -> "role";
            default -> "adminId";
        };
        AdminRole roleFilter = parseAdminRole(role);
        String normalizedStatus = normalizeStatus(status);

        Specification<AdminUserModel> spec = (root, q, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                preds.add(SpecificationSupport.anyContainsIgnoreCase(cb, query.trim(),
                        root.get("fullName"), root.get("emailAddress"), root.get("employeeCode"), root.get("department")));
            }
            if (roleFilter != null) {
                preds.add(cb.equal(root.get("role"), roleFilter));
            }
            if (normalizedStatus != null) {
                switch (normalizedStatus) {
                    case "ACTIVE" -> preds.add(cb.and(
                            cb.isTrue(root.get("isActive")),
                            cb.isFalse(root.get("isUserBlocked")),
                            cb.isFalse(root.get("isDeleted"))));
                    case "BLOCKED" -> preds.add(cb.isTrue(root.get("isUserBlocked")));
                    case "INACTIVE" -> preds.add(cb.isFalse(root.get("isActive")));
                    case "DELETED" -> preds.add(cb.isTrue(root.get("isDeleted")));
                }
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };

        return adminUserDAO.findAll(spec, Paging.of(pageNo, noOfRecords, 10, Sort.by(direction, sortField)))
                .map(StaffAdminServiceImpl::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetailDTO getStaffDetail(String identifier) {
        return toDetail(resolve(identifier));
    }

    @Override
    @Transactional
    public UserSummaryDTO updateStaffStatus(String identifier, UserStatusUpdateRequestDTO request) {
        if (request.getIsBlocked() == null && request.getIsDeleted() == null) {
            throw BusinessException.badRequest("Provide isBlocked and/or isDeleted");
        }
        AdminUserModel actor = currentAdmin.get();
        AdminUserModel target = resolve(identifier);
        staffGuard.assertCanModerate(actor, target);

        String remarks = request.getRemarks().trim();
        boolean revokeTokens = false;

        if (Boolean.TRUE.equals(request.getIsBlocked()) && !target.isUserBlocked()) {
            staffGuard.assertNotLastActiveAdmin(target);
            Map<String, Object> before = statusSnapshot(target);
            target.setUserBlocked(true);
            target.setEmploymentStatus("BLOCKED");
            revokeTokens = true;
            audit.record("STAFF_BLOCKED", AuditTarget.ADMIN_ACCOUNT, target.getAdminId(),
                    before, statusSnapshot(target), remarks);
        } else if (Boolean.FALSE.equals(request.getIsBlocked()) && target.isUserBlocked()) {
            Map<String, Object> before = statusSnapshot(target);
            target.setUserBlocked(false);
            target.setEmploymentStatus(target.isDeleted() ? "DELETED" : "ACTIVE");
            audit.record("STAFF_UNBLOCKED", AuditTarget.ADMIN_ACCOUNT, target.getAdminId(),
                    before, statusSnapshot(target), remarks);
        }

        if (Boolean.TRUE.equals(request.getIsDeleted()) && !target.isDeleted()) {
            staffGuard.assertNotLastActiveAdmin(target);
            Map<String, Object> before = statusSnapshot(target);
            target.setDeleted(true);
            target.setActive(false);
            target.setDeletedAt(System.currentTimeMillis());
            target.setEmploymentStatus("DELETED");
            revokeTokens = true;
            audit.record("STAFF_DELETED", AuditTarget.ADMIN_ACCOUNT, target.getAdminId(),
                    before, statusSnapshot(target), remarks);
        } else if (Boolean.FALSE.equals(request.getIsDeleted()) && target.isDeleted()) {
            Map<String, Object> before = statusSnapshot(target);
            target.setDeleted(false);
            target.setActive(true);
            target.setDeletedAt(null);
            target.setEmploymentStatus(target.isUserBlocked() ? "BLOCKED" : "ACTIVE");
            audit.record("STAFF_RESTORED", AuditTarget.ADMIN_ACCOUNT, target.getAdminId(),
                    before, statusSnapshot(target), remarks);
        }

        if (revokeTokens) {
            target.setTokenVersion(target.getTokenVersion() + 1L);
            adminRefreshTokenService.deleteByAdmin(target);
        }
        target.setUpdatedByAdminId(actor.getAdminId());
        target.setUpdatedAt(System.currentTimeMillis());
        target = adminUserDAO.save(target);
        return toSummary(target);
    }

    @Override
    @Transactional
    public UserDetailDTO updateStaffRole(String identifier, StaffRoleUpdateRequestDTO request) {
        AdminUserModel actor = currentAdmin.get();
        AdminUserModel target = resolve(identifier);
        staffGuard.assertCanModerate(actor, target);

        AdminRole nextRole = request.getRole();
        String remarks = request.getRemarks().trim();
        AdminRole previous = target.getRole();
        if (previous == nextRole) {
            throw BusinessException.conflict("Staff account already has role " + nextRole.name());
        }
        if (previous == AdminRole.ADMIN && nextRole != AdminRole.ADMIN) {
            staffGuard.assertNotLastActiveAdmin(target);
        }

        Map<String, Object> before = AdminAuditService.snapshot("role", previous != null ? previous.name() : null);
        target.setRole(nextRole);
        target.setTokenVersion(target.getTokenVersion() + 1L);
        target.setUpdatedByAdminId(actor.getAdminId());
        target.setUpdatedAt(System.currentTimeMillis());
        target = adminUserDAO.save(target);
        adminRefreshTokenService.deleteByAdmin(target);

        audit.record("STAFF_ROLE_CHANGED", AuditTarget.ADMIN_ACCOUNT, target.getAdminId(),
                before, AdminAuditService.snapshot("role", nextRole.name()), remarks);
        return toDetail(target);
    }

    private AdminUserModel resolve(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw BusinessException.badRequest("Staff identifier is required");
        }
        String clean = identifier.trim();
        Optional<AdminUserModel> found;
        if (clean.contains("@")) {
            found = adminUserDAO.findByEmailAddressIgnoreCase(clean);
        } else {
            Long id = HashIdUtil.decodeOrParse(clean);
            found = id != null ? adminUserDAO.findById(id) : Optional.empty();
        }
        return found.orElseThrow(() -> BusinessException.notFound("Staff account not found: " + identifier));
    }

    private static AdminRole parseAdminRole(String role) {
        if (role == null || role.isBlank() || "ALL".equalsIgnoreCase(role.trim())) {
            return null;
        }
        try {
            return AdminRole.fromString(role);
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest(
                    "Invalid staff role '" + role + "'. Allowed: ALL, ADMIN, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE");
        }
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        String upper = status.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "BLOCKED", "INACTIVE", "DELETED").contains(upper)) {
            throw BusinessException.badRequest("Invalid staff status '" + status + "'. Allowed: ALL, ACTIVE, BLOCKED, INACTIVE, DELETED");
        }
        return upper;
    }

    private static Map<String, Object> statusSnapshot(AdminUserModel a) {
        return AdminAuditService.snapshot(
                "isActive", a.isActive(),
                "isBlocked", a.isUserBlocked(),
                "isDeleted", a.isDeleted(),
                "employmentStatus", a.getEmploymentStatus());
    }

    private static UserSummaryDTO toSummary(AdminUserModel a) {
        Role mappedRole = a.getRole() != null ? Role.valueOf(a.getRole().name()) : Role.SUPPORT;
        return UserSummaryDTO.builder()
                .userId(HashIdUtil.encode(a.getAdminId()))
                .numericId(a.getAdminId())
                .fullName(a.getFullName())
                .email(a.getEmailAddress())
                .phoneNumber(a.getMobileNumber())
                .role(mappedRole)
                .profileImageUrl(UserAdminServiceImpl.signedUrl(a.getProfileImageUrl()))
                .headline(a.getDesignation())
                .city(a.getWorkLocation())
                .isBlocked(a.isUserBlocked())
                .isDeleted(a.isDeleted())
                .deletedAt(a.getDeletedAt())
                .createdAt(a.getCreatedAt())
                .lastLoginAt(a.getLastLoginAt())
                .build();
    }

    private static UserDetailDTO toDetail(AdminUserModel admin) {
        List<EducationDTO> educations = admin.getEducationDetails() == null ? List.of() :
                admin.getEducationDetails().stream().map(e -> EducationDTO.builder()
                        .educationId(HashIdUtil.encode(e.getEducationId()))
                        .educationType(e.getEducationType())
                        .schoolName(e.getSchoolName())
                        .scoredMarks(e.getScoredMarks())
                        .totalMarks(e.getTotalMarks())
                        .boardName(e.getBoardName())
                        .location(e.getLocation())
                        .educationTypeStream(e.getEducationTypeStream())
                        .sessionStart(e.getSessionStart())
                        .sessionEnd(e.getSessionEnd())
                        .build()).toList();
        List<ExperienceDTO> experiences = admin.getProfessionalDetails() == null ? List.of() :
                admin.getProfessionalDetails().stream().map(p -> ExperienceDTO.builder()
                        .experienceId(HashIdUtil.encode(p.getProfessionalId()))
                        .companyName(p.getCompanyName())
                        .designation(p.getDesignation())
                        .joinedFrom(p.getJoinedFrom())
                        .toDate(p.getToDate())
                        .joiningType(p.getJoiningType())
                        .location(p.getLocation())
                        .description(p.getDescription())
                        .build()).toList();

        Role mappedRole = admin.getRole() != null ? Role.valueOf(admin.getRole().name()) : Role.SUPPORT;
        return UserDetailDTO.builder()
                .userId(HashIdUtil.encode(admin.getAdminId()))
                .numericId(admin.getAdminId())
                .fullName(admin.getFullName())
                .email(admin.getEmailAddress())
                .phoneNumber(admin.getMobileNumber())
                .role(mappedRole)
                .employeeCode(admin.getEmployeeCode())
                .department(admin.getDepartment())
                .designation(admin.getDesignation())
                .employmentType(admin.getEmploymentType())
                .employmentStatus(admin.getEmploymentStatus())
                .workLocation(admin.getWorkLocation())
                .joiningDate(admin.getJoiningDate())
                .profileImageUrl(UserAdminServiceImpl.signedUrl(admin.getProfileImageUrl()))
                .headline(admin.getDesignation())
                .city(admin.getWorkLocation())
                .isEmailVerified(admin.isActive())
                .isBlocked(admin.isUserBlocked())
                .isDeleted(admin.isDeleted())
                .deletedAt(admin.getDeletedAt())
                .educations(educations)
                .experiences(experiences)
                .createdAt(admin.getCreatedAt())
                .lastLoginAt(admin.getLastLoginAt())
                .build();
    }
}
