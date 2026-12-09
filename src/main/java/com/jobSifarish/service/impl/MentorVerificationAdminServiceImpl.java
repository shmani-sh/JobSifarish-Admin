package com.jobSifarish.service.impl;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.audit.AdminAuditService;
import com.jobSifarish.audit.AuditTarget;
import com.jobSifarish.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.dto.MentorVerificationDecisionRequestDTO;
import com.jobSifarish.dto.MentorVerificationItemDTO;
import com.jobSifarish.exception.BusinessException;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.service.MentorVerificationAdminService;
import com.jobSifarish.service.SessionAdminService;
import com.jobSifarish.specification.MentorRequestSpecifications;
import com.jobSifarish.specification.criteria.MentorRequestCriteria;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dto.AchievementDTO;
import com.jobSifarish.user.dto.EducationDTO;
import com.jobSifarish.user.dto.ExperienceDTO;
import com.jobSifarish.user.dto.SkillDTO;
import com.jobSifarish.user.entity.RequestedUserForLiveSessionApprovalDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.Paging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Locale;

/**
 * Mentor verification workflow: PENDING -> APPROVED | REJECTED, and APPROVED -> REVOKED.
 * A request is always addressed by its own id (the encoded {@code requestId} returned by the list), never
 * by a number that could also be a user id; user/email lookups have their own endpoint.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MentorVerificationAdminServiceImpl implements MentorVerificationAdminService {

    private final RequestedUserForLiveSessionApprovalDAO approvalDAO;
    private final UserDAO userDAO;
    private final SessionAdminService sessionAdminService;
    private final CurrentAdmin currentAdmin;
    private final AdminAuditService audit;
    private final NotificationEventPublisher notifications;

    private static final java.util.Set<String> ALLOWED_STATUSES = java.util.Set.of(PENDING, APPROVED, REJECTED, REVOKED);

    @Override
    @Transactional(readOnly = true)
    public Page<MentorVerificationItemDTO> list(String query, String status, int pageNo, int noOfRecords) {
        String normalizedStatus = parseStatusFilter(status);
        MentorRequestCriteria criteria = new MentorRequestCriteria(query, normalizedStatus);
        return approvalDAO.findAll(MentorRequestSpecifications.matching(criteria),
                        Paging.of(pageNo, noOfRecords, 10, Sort.by("requestedId").descending()))
                .map(this::toDTO);
    }

    private static String parseStatusFilter(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        String upper = status.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(upper)) {
            throw BusinessException.badRequest("Invalid status '" + status + "'. Allowed: ALL, PENDING, APPROVED, REJECTED, REVOKED");
        }
        return upper;
    }

    @Override
    @Transactional(readOnly = true)
    public MentorVerificationItemDTO getByRequestId(String requestId) {
        return toDTO(loadByRequestId(requestId));
    }

    @Override
    @Transactional(readOnly = true)
    public MentorVerificationItemDTO getByUser(String userIdOrEmail) {
        String clean = userIdOrEmail == null ? "" : userIdOrEmail.trim();
        RequestedUserForLiveSessionApprovalDO approval;
        if (clean.contains("@")) {
            approval = approvalDAO.findByRequestedUserDO_EmailAddressIgnoreCase(clean).orElse(null);
        } else {
            Long userId = HashIdUtil.decodeOrParse(clean);
            approval = userId == null ? null : approvalDAO.findByRequestedUserDO_UserId(userId).orElse(null);
        }
        if (approval == null) {
            throw BusinessException.notFound("No mentor verification request for user " + userIdOrEmail);
        }
        return toDTO(approval);
    }

    @Override
    @Transactional
    public MentorVerificationItemDTO decide(String requestId, MentorVerificationDecisionRequestDTO request) {
        RequestedUserForLiveSessionApprovalDO approval = loadByRequestId(requestId);
        String current = approval.getStatus() == null ? PENDING : approval.getStatus().toUpperCase(Locale.ROOT);
        if (!PENDING.equals(current)) {
            throw BusinessException.conflict("Request was already " + current
                    + (APPROVED.equals(current) ? "; use the revoke action to withdraw a verification" : ""));
        }
        UserDO user = requireUser(approval);
        boolean approved = Boolean.TRUE.equals(request.getIsApproved());
        String remarks = request.getRemarks() == null ? null : request.getRemarks().trim();
        if (!approved && (remarks == null || remarks.isEmpty())) {
            throw BusinessException.badRequest("Remarks are required when rejecting a request (they are shown to the applicant)");
        }
        if (approved && (user.isUserBlocked() || user.isDeleted())) {
            throw BusinessException.conflict("Blocked or deleted accounts cannot be approved as mentors");
        }

        AdminUserModel admin = currentAdmin.get();
        var before = AdminAuditService.snapshot("status", current, "mentorVerified", user.isMentorVerified(),
                "sessionRatePerMinute", user.getSessionRatePerMinute(), "customCommission", user.getCustomCommissionPercentage());

        user.setMentorVerified(approved);
        user.setAvailableForSession(approved);
        if (approved) {
            if (user.getSessionRatePerMinute() == null && approval.getProposedRatePerMinute() != null) {
                user.setSessionRatePerMinute(approval.getProposedRatePerMinute());
            }
            if (request.getCustomCommissionPercentage() != null) {
                user.setCustomCommissionPercentage(request.getCustomCommissionPercentage());
            }
        }
        userDAO.save(user);

        approval.setStatus(approved ? APPROVED : REJECTED);
        approval.setReviewedTime(System.currentTimeMillis());
        approval.setReviewedByAdminEmail(admin.getEmailAddress());
        approval.setRemarks(remarks);
        approvalDAO.save(approval);

        audit.record(approved ? "MENTOR_APPROVED" : "MENTOR_REJECTED", AuditTarget.MENTOR_VERIFICATION, approval.getRequestedId(),
                before, AdminAuditService.snapshot("status", approval.getStatus(), "mentorVerified", approved,
                        "sessionRatePerMinute", user.getSessionRatePerMinute(), "customCommission", user.getCustomCommissionPercentage()),
                remarks);

        if (approved) {
            notifications.publish(null, user, NotificationType.MENTOR_VERIFIED, approval.getRequestedId(),
                    "Congratulations! Your mentor profile has been verified. You can now host live consultation sessions.",
                    "/dashboard/mentor");
        } else {
            notifications.publish(null, user, NotificationType.MENTOR_REJECTED, approval.getRequestedId(),
                    "Your mentor verification request was not approved. Reason: " + remarks, "/profile");
        }
        return toDTO(approval);
    }

    /**
     * Withdraws an approved verification: the mentor can no longer host, and their upcoming sessions are
     * cancelled with refunds so learners are not left with paid bookings nobody will attend.
     */
    @Override
    @Transactional
    public MentorVerificationItemDTO revoke(String requestId, String remarks) {
        RequestedUserForLiveSessionApprovalDO approval = loadByRequestId(requestId);
        if (!APPROVED.equalsIgnoreCase(approval.getStatus())) {
            throw BusinessException.conflict("Only APPROVED verifications can be revoked (current: " + approval.getStatus() + ")");
        }
        UserDO user = requireUser(approval);
        AdminUserModel admin = currentAdmin.get();

        user.setMentorVerified(false);
        user.setAvailableForSession(false);
        userDAO.save(user);
        SessionAdminService.CancellationSummary summary =
                sessionAdminService.cancelUpcomingSessions(user, true, "Mentor verification revoked: " + remarks);

        approval.setStatus(REVOKED);
        approval.setReviewedTime(System.currentTimeMillis());
        approval.setReviewedByAdminEmail(admin.getEmailAddress());
        approval.setRemarks(remarks);
        approvalDAO.save(approval);

        audit.record("MENTOR_REVOKED", AuditTarget.MENTOR_VERIFICATION, approval.getRequestedId(),
                AdminAuditService.snapshot("status", APPROVED),
                AdminAuditService.snapshot("status", REVOKED, "cancelledSessions", summary.cancelledSessions(),
                        "refundsIssued", summary.refundsIssued(), "refundIssues", summary.refundIssues()),
                remarks);
        notifications.publish(null, user, NotificationType.MENTOR_REJECTED, approval.getRequestedId(),
                "Your mentor verification has been withdrawn. Reason: " + remarks, "/profile");
        return toDTO(approval);
    }

    private RequestedUserForLiveSessionApprovalDO loadByRequestId(String requestId) {
        Long id = HashIdUtil.decodeOrParse(requestId == null ? null : requestId.trim());
        if (id == null) {
            throw BusinessException.badRequest("Invalid request id: " + requestId);
        }
        return approvalDAO.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Mentor verification request not found: " + requestId));
    }

    private UserDO requireUser(RequestedUserForLiveSessionApprovalDO approval) {
        if (approval.getRequestedUserDO() == null) {
            throw BusinessException.notFound("Associated user profile not found");
        }
        return approval.getRequestedUserDO();
    }

    private MentorVerificationItemDTO toDTO(RequestedUserForLiveSessionApprovalDO approval) {
        UserDO user = approval.getRequestedUserDO();
        if (user == null) {
            return MentorVerificationItemDTO.builder()
                    .requestId(HashIdUtil.encode(approval.getRequestedId()))
                    .status(approval.getStatus())
                    .requestedAt(approval.getRequestedTime())
                    .reviewedAt(approval.getReviewedTime())
                    .remarks(approval.getRemarks())
                    .build();
        }
        return MentorVerificationItemDTO.builder()
                .requestId(HashIdUtil.encode(approval.getRequestedId()))
                .userId(HashIdUtil.encode(user.getUserId()))
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .phoneNumber(user.getMobileNumber())
                .profileImageUrl(signedUrl(user.getProfileImageUrl()))
                .headline(user.getJobProfileName())
                .city(user.getCity())
                .state(user.getState())
                .country(user.getCountry())
                .aboutMe(user.getAboutMe())
                .linkedinUrl(user.getLinkedinUrl())
                .githubUrl(user.getGithubUrl())
                .portfolioUrl(user.getPortfolioUrl())
                .twitterUrl(user.getTwitterUrl())
                .sessionRatePerMinute(user.getSessionRatePerMinute() != null ? user.getSessionRatePerMinute() : approval.getProposedRatePerMinute())
                .sessionDiscountPercentage(user.getSessionDiscountPercentage())
                .customCommissionPercentage(user.getCustomCommissionPercentage())
                .status(approval.getStatus() != null ? approval.getStatus() : PENDING)
                .requestedAt(approval.getRequestedTime())
                .reviewedAt(approval.getReviewedTime())
                .reviewedByAdmin(approval.getReviewedByAdminEmail())
                .remarks(approval.getRemarks())
                .isMentorVerified(user.isMentorVerified())
                .skills(user.getSkillSetDOs() == null ? Collections.emptyList() : user.getSkillSetDOs().stream().map(SkillDTO::fromEntity).toList())
                .experiences(user.getProfessionalDOs() == null ? Collections.emptyList() : user.getProfessionalDOs().stream().map(ExperienceDTO::fromEntity).toList())
                .educations(user.getEducationDetailList() == null ? Collections.emptyList() : user.getEducationDetailList().stream().map(EducationDTO::fromEntity).toList())
                .achievements(user.getAchievementDOs() == null ? Collections.emptyList() : user.getAchievementDOs().stream().map(AchievementDTO::fromEntity).toList())
                .build();
    }

    private static String signedUrl(String path) {
        if (path == null || path.isBlank()) return path;
        try {
            String signed = AWSS3Utils.getS3DownloadUrl(path);
            return signed != null ? signed : path;
        } catch (Exception e) {
            return path;
        }
    }
}
