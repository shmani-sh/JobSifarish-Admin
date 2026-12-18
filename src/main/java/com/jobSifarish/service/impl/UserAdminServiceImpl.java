package com.jobSifarish.service.impl;

import com.jobSifarish.admin.dao.AdminUserDAO;
import com.jobSifarish.admin.entity.AdminEducationDetailModel;
import com.jobSifarish.admin.entity.AdminProfessionalDetailModel;
import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dao.projection.IdCount;
import com.jobSifarish.dto.*;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.dao.JobDAO;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.dao.CancellationStrikeLogDAO;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.security.StaffGuard;
import com.jobSifarish.security.role.Role;
import com.jobSifarish.service.AccountModerationService;
import com.jobSifarish.service.UserAdminService;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.specification.UserSpecifications;
import com.jobSifarish.specification.criteria.UserCriteria;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dao.UserFriendDAO;
import com.jobSifarish.user.dao.UserRatingDAO;
import com.jobSifarish.user.dto.*;
import com.jobSifarish.user.entity.ReportUserDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserRatingDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAdminServiceImpl implements UserAdminService {

    private final UserDAO userDAO;
    private final AdminUserDAO adminUserDAO;
    private final UserRatingDAO userRatingDAO;
    private final ReportUserDAO reportUserDAO;
    private final LiveSessionDAO liveSessionDAO;
    private final UserFriendDAO userFriendDAO;
    private final JobDAO jobDAO;
    private final ApplyJobDAO applyJobDAO;
    private final AccountModerationService accountModeration;
    private final StaffGuard staffGuard;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;

    @Autowired(required = false)
    private CancellationStrikeLogDAO strikeLogDAO;
    @Autowired(required = false)
    private NotificationEventPublisher notifications;

    // ------------------------------------------------------------------ directory

    @Override
    @Transactional(readOnly = true)
    public Page<UserSummaryDTO> getUsers(String query, String role, String status, Boolean mentorVerified,
                                         Boolean emailVerified, String sortBy, String sortDir, int pageNo, int noOfRecords) {
        return getUsers(query, role, status, mentorVerified, emailVerified, null, sortBy, sortDir, pageNo, noOfRecords);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserSummaryDTO> getUsers(String query, String role, String status, Boolean mentorVerified, Boolean emailVerified,
                                         com.jobSifarish.analytics.UserFilter filter, String sortBy, String sortDir,
                                         int pageNo, int noOfRecords) {
        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        if ("memberfor".equalsIgnoreCase(sortBy)) direction = direction == Sort.Direction.ASC ? Sort.Direction.DESC : Sort.Direction.ASC;
        String sortField = switch (sortBy == null ? "" : sortBy.toLowerCase(Locale.ROOT)) {
            case "fullname", "name" -> "fullName";
            case "email" -> "emailAddress";
            case "rating", "overallrating" -> "overAllRating";
            case "joined", "createdat", "memberfor" -> "createdAt";
            case "lastactive", "lastactiveat", "lastseen" -> "lastActiveAt";
            case "lastlogin", "lastloginat" -> "lastLoginAt";
            default -> "userId";
        };
        UserCriteria criteria = new UserCriteria(query, parseRole(role), UserCriteria.AccountState.parse(status),
                mentorVerified, emailVerified);

        Page<UserDO> result = userDAO.findAll(Specification.allOf(UserSpecifications.matching(criteria),
                        UserSpecifications.filter(filter == null ? null : filter.resolve(System.currentTimeMillis()))),
                Paging.of(pageNo, noOfRecords, 10, Sort.by(direction, sortField)));
        List<Long> ids = result.getContent().stream().map(UserDO::getUserId).toList();
        Map<Long, Long> reportCounts = ids.isEmpty() ? Map.of() : IdCount.toMap(reportUserDAO.countByReportedUserIds(ids));
        return result.map(u -> toSummary(u, reportCounts.getOrDefault(u.getUserId(), 0L).intValue()));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetailDTO getUserDetail(String identifier) {
        return toDetail(resolve(identifier));
    }

    // ------------------------------------------------------------------ governance

    @Override
    @Transactional
    public UserSummaryDTO updateUserStatus(String identifier, UserStatusUpdateRequestDTO request) {
        UserDO target = resolve(identifier);
        String remarks = request.getRemarks().trim();
        if (request.getIsBlocked() == null && request.getIsDeleted() == null) {
            throw BusinessException.badRequest("Provide isBlocked and/or isDeleted");
        }
        if (request.getIsDeleted() != null && !currentAdmin.isAdmin()) {
            throw BusinessException.forbidden("Only an administrator can delete or restore accounts");
        }
        if (Boolean.TRUE.equals(request.getIsBlocked()) && !target.isUserBlocked()) {
            accountModeration.block(target, remarks, "USER_BLOCKED");
        } else if (Boolean.FALSE.equals(request.getIsBlocked()) && target.isUserBlocked()) {
            accountModeration.unblock(target, remarks);
        }
        if (Boolean.TRUE.equals(request.getIsDeleted()) && !target.isDeleted()) {
            accountModeration.softDelete(target, remarks);
        } else if (Boolean.FALSE.equals(request.getIsDeleted()) && target.isDeleted()) {
            accountModeration.restore(target, remarks);
        }
        return toSummary(target, (int) reportUserDAO.countByReportedToUserDO(target));
    }

    @Override
    @Transactional
    public UserSummaryDTO softDelete(String identifier, String remarks) {
        UserDO target = resolve(identifier);
        if (target.isDeleted()) {
            throw BusinessException.conflict("Account is already deleted");
        }
        accountModeration.softDelete(target, requireRemarks(remarks));
        return toSummary(target, (int) reportUserDAO.countByReportedToUserDO(target));
    }

    @Override
    @Transactional
    public UserSummaryDTO restore(String identifier, String remarks) {
        UserDO target = resolve(identifier);
        if (!target.isDeleted()) {
            throw BusinessException.conflict("Account is not deleted");
        }
        accountModeration.restore(target, requireRemarks(remarks));
        return toSummary(target, (int) reportUserDAO.countByReportedToUserDO(target));
    }

    /**
     * Edits profile fields and the role. Blocking and mentor verification are NOT editable here: they have
     * their own endpoints that also cancel/refund sessions and notify the user.
     */
    @Override
    @Transactional
    public UserDetailDTO updateUserProfile(String identifier, UserProfileUpdateRequestDTO request) {
        UserDO target = resolve(identifier);
        AdminUserModel actor = currentAdmin.get();
        staffGuard.assertCanModerate(actor, target);
        if (request.getIsBlocked() != null) {
            throw BusinessException.badRequest("Use PATCH /api/admin/platform-users/{userId}/status to block or unblock");
        }
        if (request.getIsMentorVerified() != null && request.getIsMentorVerified() != target.isMentorVerified()) {
            throw BusinessException.badRequest("Use the mentor verification endpoints to approve or revoke a mentor");
        }

        Map<String, Object> before = profileSnapshot(target);
        if (request.getRole() != null && request.getRole() != target.getUserRole()) {
            if (CurrentAdmin.isStaff(request.getRole())) {
                throw BusinessException.badRequest("Customer accounts can only have USER or RECRUITER role; manage staff accounts via /api/admin/staff");
            }
            if (target.getUserRole() == Role.ADMIN) {
                staffGuard.assertNotLastActiveAdmin(target);
            }
            target.setUserRole(request.getRole());
        }
        applyProfileFields(target, request);
        userDAO.save(target);
        audit.record(before.get("role") != target.getUserRole() ? "USER_ROLE_CHANGED" : "USER_PROFILE_UPDATED",
                AuditTarget.USER, target.getUserId(), before, profileSnapshot(target), null);
        return toDetail(target);
    }

    // ------------------------------------------------------------------ self profile (public.admin_user_model)

    @Override
    @Transactional(readOnly = true)
    public UserDetailDTO getSelfProfile() {
        return toAdminDetail(reloadAdmin(currentAdmin.get()));
    }

    @Override
    @Transactional
    public UserDetailDTO updateSelfProfile(UserProfileUpdateRequestDTO dto) {
        AdminUserModel admin = reloadAdmin(currentAdmin.get());
        if (dto.getRole() != null || dto.getIsBlocked() != null || dto.getIsMentorVerified() != null) {
            throw BusinessException.forbidden("You cannot change your own role, block status or verification");
        }
        Map<String, Object> before = adminProfileSnapshot(admin);
        if (dto.getFullName() != null) {
            if (dto.getFullName().isBlank()) {
                throw BusinessException.badRequest("Full name cannot be blank");
            }
            admin.setFullName(dto.getFullName().trim());
        }
        if (dto.getPhoneNumber() != null) {
            String phone = dto.getPhoneNumber().isBlank() ? null : dto.getPhoneNumber().trim();
            if (phone != null && !phone.equals(admin.getMobileNumber()) && adminUserDAO.existsByMobileNumber(phone)) {
                throw BusinessException.conflict("Mobile number is already assigned to another admin account");
            }
            admin.setMobileNumber(phone);
        }
        if (dto.getHeadline() != null) {
            admin.setDesignation(dto.getHeadline().isBlank() ? null : dto.getHeadline().trim());
        }
        if (dto.getCity() != null) {
            admin.setWorkLocation(dto.getCity().isBlank() ? null : dto.getCity().trim());
        }
        admin.setUpdatedByAdminId(admin.getAdminId());
        admin.setUpdatedAt(System.currentTimeMillis());
        admin = adminUserDAO.save(admin);

        audit.record("ADMIN_SELF_PROFILE_UPDATED", AuditTarget.ADMIN_ACCOUNT, admin.getAdminId(),
                before, adminProfileSnapshot(admin), null);
        return toAdminDetail(admin);
    }

    // ------------------------------------------------------------------ strikes & cooldown (v2.1.0)

    @Override
    @Transactional(readOnly = true)
    public UserStrikeSummaryDTO getUserStrikes(String identifier, int pageNo, int noOfRecords) {
        UserDO user = resolve(identifier);
        long now = System.currentTimeMillis();
        long thirtyDaysAgo = now - 30L * 24L * 60L * 60L * 1000L;
        int last30 = strikeLogDAO == null ? 0 : strikeLogDAO.sumStrikeWeightSince(user, thirtyDaysAgo);
        long total = strikeLogDAO == null ? 0L : strikeLogDAO.countByUser(user);
        List<UserStrikeSummaryDTO.StrikeItem> strikes = strikeLogDAO == null ? List.of() :
                strikeLogDAO.findByUserOrderByCreatedAtDesc(user, Paging.of(pageNo, noOfRecords, 20, Sort.unsorted()))
                        .getContent().stream()
                        .map(UserStrikeSummaryDTO.StrikeItem::from)
                        .toList();
        return UserStrikeSummaryDTO.builder()
                .userId(HashIdUtil.encode(user.getUserId()))
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .bookingCooldownUntil(user.getBookingCooldownUntil())
                .cooldownActive(user.getBookingCooldownUntil() != null && user.getBookingCooldownUntil() > now)
                .strikesLast30Days(last30)
                .totalStrikes(total)
                .strikes(strikes)
                .build();
    }

    @Override
    @Transactional
    public UserSummaryDTO clearBookingCooldown(String identifier, String remarks) {
        UserDO user = resolve(identifier);
        Long previous = user.getBookingCooldownUntil();
        user.setBookingCooldownUntil(null);
        userDAO.save(user);
        audit.record("USER_COOLDOWN_CLEARED", AuditTarget.CANCELLATION_STRIKE, user.getUserId(),
                AdminAuditService.snapshot("bookingCooldownUntil", previous),
                AdminAuditService.snapshot("bookingCooldownUntil", null),
                requireRemarks(remarks));
        if (notifications != null) {
            notifications.publish(null, user, NotificationType.SYSTEM_ALERT, user.getUserId(),
                    "Your session booking cooldown has been lifted by the JobSifarish team.");
        }
        return toSummary(user, (int) reportUserDAO.countByReportedToUserDO(user));
    }

    // ------------------------------------------------------------------ mapping

    private static void applyProfileFields(UserDO user, UserProfileUpdateRequestDTO r) {
        if (r.getFullName() != null && !r.getFullName().isBlank()) user.setFullName(r.getFullName().trim());
        if (r.getPhoneNumber() != null) user.setMobileNumber(r.getPhoneNumber().isBlank() ? null : r.getPhoneNumber().trim());
        if (r.getHeadline() != null) user.setJobProfileName(r.getHeadline().trim());
        if (r.getAboutMe() != null) user.setAboutMe(r.getAboutMe().trim());
        if (r.getCity() != null) user.setCity(r.getCity().trim());
        if (r.getState() != null) user.setState(r.getState().trim());
        if (r.getCountry() != null) user.setCountry(r.getCountry().trim());
        if (r.getAddress() != null) user.setAddress(r.getAddress().trim());
        if (r.getLinkedinUrl() != null) user.setLinkedinUrl(r.getLinkedinUrl().trim());
        if (r.getGithubUrl() != null) user.setGithubUrl(r.getGithubUrl().trim());
        if (r.getPortfolioUrl() != null) user.setPortfolioUrl(r.getPortfolioUrl().trim());
        if (r.getTwitterUrl() != null) user.setTwitterUrl(r.getTwitterUrl().trim());
    }

    private static Map<String, Object> profileSnapshot(UserDO u) {
        return AdminAuditService.snapshot("fullName", u.getFullName(), "phone", u.getMobileNumber(),
                "headline", u.getJobProfileName(), "city", u.getCity(), "role", u.getUserRole());
    }

    private static Map<String, Object> adminProfileSnapshot(AdminUserModel a) {
        return AdminAuditService.snapshot("fullName", a.getFullName(), "phone", a.getMobileNumber(),
                "designation", a.getDesignation(), "workLocation", a.getWorkLocation(), "role", a.getRole());
    }

    public static UserSummaryDTO toSummary(UserDO user, int reportsCount) {
        return UserSummaryDTO.builder()
                .userId(HashIdUtil.encode(user.getUserId()))
                .numericId(user.getUserId())
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .phoneNumber(user.getMobileNumber())
                .role(user.getUserRole())
                .profileImageUrl(signedUrl(user.getProfileImageUrl()))
                .headline(user.getJobProfileName())
                .city(user.getCity())
                .state(user.getState())
                .country(user.getCountry())
                .isBlocked(user.isUserBlocked())
                .isDeleted(user.isDeleted())
                .deletedAt(user.getDeletedAt())
                .isMentorVerified(user.isMentorVerified())
                .isAvailableForSession(user.isAvailableForSession())
                .reportCount(reportsCount)
                .overallRating(user.getOverAllRating())
                .bookingCooldownUntil(user.getBookingCooldownUntil())
                .pendingDuesAmount(user.getPendingDuesAmount())
                .createdAt(user.getCreatedAt())
                .lastLoginAt(user.getLastLoginAt())
                .lastActiveAt(com.jobSifarish.analytics.Membership.lastSeen(user.getLastActiveAt(), user.getLastLoginAt()))
                .daysSinceActive(com.jobSifarish.analytics.Membership.daysSince(com.jobSifarish.analytics.Membership.lastSeen(user.getLastActiveAt(), user.getLastLoginAt()), System.currentTimeMillis()))
                .memberForDays(com.jobSifarish.analytics.Membership.daysSince(user.getCreatedAt(), System.currentTimeMillis()))
                .memberFor(com.jobSifarish.analytics.Membership.text(user.getCreatedAt(), System.currentTimeMillis()))
                .build();
    }

    private UserDetailDTO toAdminDetail(AdminUserModel admin) {
        List<EducationDTO> educations = admin.getEducationDetails() == null ? List.of() :
                admin.getEducationDetails().stream().map(UserAdminServiceImpl::toAdminEducationDTO).toList();
        List<ExperienceDTO> experiences = admin.getProfessionalDetails() == null ? List.of() :
                admin.getProfessionalDetails().stream().map(UserAdminServiceImpl::toAdminExperienceDTO).toList();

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
                .profileImageUrl(signedUrl(admin.getProfileImageUrl()))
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

    private static EducationDTO toAdminEducationDTO(AdminEducationDetailModel e) {
        return EducationDTO.builder()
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
                .build();
    }

    private static ExperienceDTO toAdminExperienceDTO(AdminProfessionalDetailModel p) {
        return ExperienceDTO.builder()
                .experienceId(HashIdUtil.encode(p.getProfessionalId()))
                .companyName(p.getCompanyName())
                .designation(p.getDesignation())
                .joinedFrom(p.getJoinedFrom())
                .toDate(p.getToDate())
                .joiningType(p.getJoiningType())
                .location(p.getLocation())
                .description(p.getDescription())
                .build();
    }

    private UserDetailDTO toDetail(UserDO user) {
        List<SkillDTO> skills = user.getSkillSetDOs() == null ? List.of() : user.getSkillSetDOs().stream().map(SkillDTO::fromEntity).toList();
        List<EducationDTO> educations = user.getEducationDetailList() == null ? List.of() : user.getEducationDetailList().stream().map(EducationDTO::fromEntity).toList();
        List<ExperienceDTO> experiences = user.getProfessionalDOs() == null ? List.of() : user.getProfessionalDOs().stream().map(ExperienceDTO::fromEntity).toList();
        List<AchievementDTO> achievements = user.getAchievementDOs() == null ? List.of() : user.getAchievementDOs().stream().map(AchievementDTO::fromEntity).toList();
        List<UserRatingDO> ratingRows = userRatingDAO.getRemarkListForUser(user);
        List<RatingReviewDTO> ratings = ratingRows == null ? List.of() : ratingRows.stream().map(RatingReviewDTO::fromEntity).toList();
        List<ReportUserDO> reportRows = reportUserDAO.getUserReportedList(user);
        List<ReportDetailsDTO> reports = reportRows.stream().map(r -> ReportDetailsDTO.fromEntity(r, false)).toList();

        return UserDetailDTO.builder()
                .userId(HashIdUtil.encode(user.getUserId()))
                .numericId(user.getUserId())
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .phoneNumber(user.getMobileNumber())
                .role(user.getUserRole())
                .profileImageUrl(signedUrl(user.getProfileImageUrl()))
                .coverImageUrl(signedUrl(user.getCoverImageUrl()))
                .headline(user.getJobProfileName())
                .aboutMe(user.getAboutMe())
                .gender(user.getGender())
                .dob(user.getDob())
                .address(user.getAddress())
                .city(user.getCity())
                .state(user.getState())
                .country(user.getCountry())
                .language(user.getLanguage())
                .linkedinUrl(user.getLinkedinUrl())
                .githubUrl(user.getGithubUrl())
                .portfolioUrl(user.getPortfolioUrl())
                .twitterUrl(user.getTwitterUrl())
                .isEmailVerified(user.isEmailVerified())
                .isBlocked(user.isUserBlocked())
                .isDeleted(user.isDeleted())
                .deletedAt(user.getDeletedAt())
                .isMentorVerified(user.isMentorVerified())
                .isAvailableForSession(user.isAvailableForSession())
                .sessionRatePerMinute(user.getSessionRatePerMinute())
                .sessionDiscountPercentage(user.getSessionDiscountPercentage())
                .profileCompleteness(completeness(user, skills, educations, experiences, achievements))
                .overallRating(user.getOverAllRating())
                .ratingsCount(ratings.size())
                .reportCount(reports.size())
                .totalConnections(userFriendDAO.getFriendCount(user))
                .hostedSessionsCount((int) liveSessionDAO.countByProvider(user))
                .bookedSessionsCount((int) liveSessionDAO.countByLearner(user))
                .jobsPostedCount((int) jobDAO.countByUserDO_UserId(user.getUserId()))
                .jobsAppliedCount((int) applyJobDAO.countByJobAppliedBy_UserId(user.getUserId()))
                .skills(skills)
                .educations(educations)
                .experiences(experiences)
                .achievements(achievements)
                .ratings(ratings)
                .reports(reports)
                .bookingCooldownUntil(user.getBookingCooldownUntil())
                .cooldownActive(user.getBookingCooldownUntil() != null && user.getBookingCooldownUntil() > System.currentTimeMillis())
                .pendingDuesAmount(user.getPendingDuesAmount())
                .createdAt(user.getCreatedAt())
                .lastLoginAt(user.getLastLoginAt())
                .lastActiveAt(com.jobSifarish.analytics.Membership.lastSeen(user.getLastActiveAt(), user.getLastLoginAt()))
                .daysSinceActive(com.jobSifarish.analytics.Membership.daysSince(com.jobSifarish.analytics.Membership.lastSeen(user.getLastActiveAt(), user.getLastLoginAt()), System.currentTimeMillis()))
                .memberForDays(com.jobSifarish.analytics.Membership.daysSince(user.getCreatedAt(), System.currentTimeMillis()))
                .memberFor(com.jobSifarish.analytics.Membership.text(user.getCreatedAt(), System.currentTimeMillis()))
                .build();
    }

    private static int completeness(UserDO u, List<?> skills, List<?> education, List<?> experiences, List<?> achievements) {
        int score = 0;
        if (notBlank(u.getProfileImageUrl())) score += 15;
        if (notBlank(u.getCoverImageUrl())) score += 5;
        if (notBlank(u.getJobProfileName())) score += 10;
        if (notBlank(u.getCity()) || notBlank(u.getState()) || notBlank(u.getCountry())) score += 10;
        if (notBlank(u.getAboutMe())) score += 10;
        if (notBlank(u.getMobileNumber())) score += 5;
        if (!education.isEmpty()) score += 15;
        if (!experiences.isEmpty()) score += 15;
        if (!skills.isEmpty()) score += Math.min(skills.size() * 3, 10);
        if (!achievements.isEmpty()) score += 5;
        return Math.min(score, 100);
    }

    private UserDO resolve(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw BusinessException.badRequest("User identifier is required");
        }
        String clean = identifier.trim();
        UserDO user = null;
        if (clean.contains("@")) {
            user = userDAO.findByEmailAddress(clean);
        } else {
            Long id = HashIdUtil.decodeOrParse(clean);
            if (id != null) user = userDAO.findById(id).orElse(null);
        }
        if (user == null) {
            throw BusinessException.notFound("User not found with identifier: " + identifier);
        }
        return user;
    }

    private AdminUserModel reloadAdmin(AdminUserModel admin) {
        return adminUserDAO.findById(admin.getAdminId())
                .orElseThrow(() -> BusinessException.notFound("Administrator account not found"));
    }

    public static Role parseRole(String role) {
        if (role == null || role.isBlank() || "ALL".equalsIgnoreCase(role.trim())) return null;
        if (!Role.isValidRole(role)) {
            throw BusinessException.badRequest(
                    "Invalid role '" + role + "'. Allowed: ALL, USER, RECRUITER, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE, ADMIN");
        }
        return Role.fromString(role);
    }

    private static String requireRemarks(String remarks) {
        if (remarks == null || remarks.isBlank()) {
            throw BusinessException.badRequest("Remarks are required for this action");
        }
        return remarks.trim();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    static String signedUrl(String path) {
        if (path == null || path.isBlank()) return path;
        try {
            String signed = AWSS3Utils.getS3DownloadUrl(path);
            return signed != null ? signed : path;
        } catch (Exception e) {
            return path;
        }
    }
}
