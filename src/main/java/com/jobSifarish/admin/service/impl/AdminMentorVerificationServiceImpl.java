package com.jobSifarish.admin.service.impl;

import com.jobSifarish.admin.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.admin.dto.MentorVerificationDecisionRequestDTO;
import com.jobSifarish.admin.dto.MentorVerificationItemDTO;
import com.jobSifarish.admin.service.AdminMentorVerificationService;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dto.AchievementDTO;
import com.jobSifarish.user.dto.EducationDTO;
import com.jobSifarish.user.dto.ExperienceDTO;
import com.jobSifarish.user.dto.SkillDTO;
import com.jobSifarish.user.entity.RequestedUserForLiveSessionApprovalDO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.HashIdUtil;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminMentorVerificationServiceImpl implements AdminMentorVerificationService {

    private final RequestedUserForLiveSessionApprovalDAO sessionApprovalDAO;
    private final UserDAO userDAO;
    private final NotificationEventPublisher notificationEventPublisher;

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<MentorVerificationItemDTO>>> getMentorVerifications(
            String query,
            String status,
            int pageNo,
            int noOfRecords) {
        try {
            int pageSize = noOfRecords > 0 ? Math.min(noOfRecords, 100) : 10;
            int pageIndex = Math.max(0, pageNo > 0 ? pageNo - 1 : 0);
            Pageable pageable = PageRequest.of(pageIndex, pageSize, Sort.by("requestedId").descending());

            Specification<RequestedUserForLiveSessionApprovalDO> spec = (root, q, cb) -> {
                List<Predicate> predicates = new ArrayList<>();
                Join<RequestedUserForLiveSessionApprovalDO, UserDO> userJoin = root.join("requestedUserDO");

                // Keyword search
                if (query != null && !query.trim().isEmpty()) {
                    String pattern = "%" + query.trim().toLowerCase() + "%";
                    Predicate namePred = cb.like(cb.lower(userJoin.get("fullName")), pattern);
                    Predicate emailPred = cb.like(cb.lower(userJoin.get("emailAddress")), pattern);
                    Predicate phonePred = cb.like(cb.lower(userJoin.get("mobileNumber")), pattern);
                    Predicate headlinePred = cb.like(cb.lower(userJoin.get("jobProfileName")), pattern);
                    Predicate cityPred = cb.like(cb.lower(userJoin.get("city")), pattern);
                    predicates.add(cb.or(namePred, emailPred, phonePred, headlinePred, cityPred));
                }

                // Status filter (PENDING, APPROVED, REJECTED, ALL)
                if (status != null && !status.trim().equalsIgnoreCase("ALL")) {
                    predicates.add(cb.equal(cb.upper(root.get("status")), status.trim().toUpperCase()));
                }

                return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
            };

            Page<RequestedUserForLiveSessionApprovalDO> page = sessionApprovalDAO.findAll(spec, pageable);
            List<MentorVerificationItemDTO> items = page.getContent().stream()
                    .map(this::mapToItemDTO)
                    .collect(Collectors.toList());

            PageMetadata metadata = PageMetadata.builder()
                    .pageNo(pageNo > 0 ? pageNo : 1)
                    .noOfRecords(pageSize)
                    .totalPages(page.getTotalPages())
                    .totalRecords(page.getTotalElements())
                    .build();

            return ResponseEntity.ok(ApiResponse.success(200, "Mentor verification requests retrieved successfully", items, metadata));

        } catch (Exception e) {
            log.error("Failed to retrieve mentor verification requests: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Failed to retrieve mentor verification requests: " + e.getMessage()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> getMentorVerificationDetail(String identifier) {
        RequestedUserForLiveSessionApprovalDO approvalDO = resolveApproval(identifier);
        if (approvalDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Mentor verification request not found with identifier: " + identifier));
        }

        MentorVerificationItemDTO detail = mapToItemDTO(approvalDO);
        return ResponseEntity.ok(ApiResponse.success(200, "Mentor verification detail retrieved successfully", detail));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<MentorVerificationItemDTO>> decideMentorVerification(
            String identifier,
            MentorVerificationDecisionRequestDTO request,
            HttpServletRequest httpServletRequest) {
        RequestedUserForLiveSessionApprovalDO approvalDO = resolveApproval(identifier);
        if (approvalDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Mentor verification request not found with identifier: " + identifier));
        }

        UserDO user = approvalDO.getRequestedUserDO();
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Associated user profile not found"));
        }

        String adminEmail = httpServletRequest != null && httpServletRequest.getUserPrincipal() != null
                ? httpServletRequest.getUserPrincipal().getName() : "admin@jobsifarish.com";

        boolean approved = Boolean.TRUE.equals(request.getIsApproved());
        user.setMentorVerified(approved);
        user.setAvailableForSession(approved);
        if (approved && request.getCustomCommissionPercentage() != null) {
            user.setCustomCommissionPercentage(request.getCustomCommissionPercentage());
        }
        userDAO.save(user);

        approvalDO.setStatus(approved ? "APPROVED" : "REJECTED");
        approvalDO.setReviewedTime(System.currentTimeMillis());
        approvalDO.setReviewedByAdminEmail(adminEmail);
        approvalDO.setRemarks(request.getRemarks() != null ? request.getRemarks().trim() : null);
        RequestedUserForLiveSessionApprovalDO savedApproval = sessionApprovalDAO.save(approvalDO);

        log.info("Administrator {} decided mentor verification for user {} (userId={}): status={}, remarks={}, customCommission={}",
                adminEmail, user.getEmailAddress(), user.getUserId(), approvalDO.getStatus(), request.getRemarks(), user.getCustomCommissionPercentage());

        // Dispatch real-time notification to user
        try {
            if (approved) {
                notificationEventPublisher.publish(
                        null,
                        user,
                        NotificationType.MENTOR_VERIFIED,
                        approvalDO.getRequestedId(),
                        "Congratulations! Your mentor profile has been verified. You can now host live consultation sessions.",
                        "/dashboard/mentor"
                );
            } else {
                String reason = request.getRemarks() != null ? " Reason: " + request.getRemarks() : "";
                notificationEventPublisher.publish(
                        null,
                        user,
                        NotificationType.MENTOR_REJECTED,
                        approvalDO.getRequestedId(),
                        "Your mentor verification request was not approved." + reason,
                        "/profile"
                );
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch mentor verification notification to {}: {}", user.getEmailAddress(), ex.getMessage());
        }

        MentorVerificationItemDTO resultDTO = mapToItemDTO(savedApproval);
        String actionMsg = approved ? "Mentor verification approved successfully" : "Mentor verification rejected";
        return ResponseEntity.ok(ApiResponse.success(200, actionMsg, resultDTO));
    }

    private RequestedUserForLiveSessionApprovalDO resolveApproval(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return null;
        }
        String clean = identifier.trim();

        // 1. Try by requestId numeric
        try {
            long reqId = Long.parseLong(clean);
            Optional<RequestedUserForLiveSessionApprovalDO> opt = sessionApprovalDAO.findById(reqId);
            if (opt.isPresent()) {
                return opt.get();
            }
        } catch (NumberFormatException ignored) {
        }

        // 2. Try by email address
        if (clean.contains("@")) {
            return sessionApprovalDAO.findByRequestedUserDO_EmailAddress(clean).orElse(null);
        }

        // 3. Try by decoded 36-char UUID or userId
        Long userId = HashIdUtil.decodeOrParse(clean);
        if (userId != null) {
            return sessionApprovalDAO.findByRequestedUserDO_UserId(userId).orElse(null);
        }

        return null;
    }

    private MentorVerificationItemDTO mapToItemDTO(RequestedUserForLiveSessionApprovalDO approval) {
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

        String profileUrl = user.getProfileImageUrl();
        try {
            if (profileUrl != null && !profileUrl.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(profileUrl);
                if (signed != null) {
                    profileUrl = signed;
                }
            }
        } catch (Exception ignored) {
        }

        // Skills
        List<SkillDTO> skills = Collections.emptyList();
        if (user.getSkillSetDOs() != null && !user.getSkillSetDOs().isEmpty()) {
            skills = user.getSkillSetDOs().stream().map(SkillDTO::fromEntity).collect(Collectors.toList());
        }

        // Experiences
        List<ExperienceDTO> experiences = Collections.emptyList();
        if (user.getProfessionalDOs() != null && !user.getProfessionalDOs().isEmpty()) {
            experiences = user.getProfessionalDOs().stream().map(ExperienceDTO::fromEntity).collect(Collectors.toList());
        }

        // Educations
        List<EducationDTO> educations = Collections.emptyList();
        if (user.getEducationDetailList() != null && !user.getEducationDetailList().isEmpty()) {
            educations = user.getEducationDetailList().stream().map(EducationDTO::fromEntity).collect(Collectors.toList());
        }

        // Achievements
        List<AchievementDTO> achievements = Collections.emptyList();
        if (user.getAchievementDOs() != null && !user.getAchievementDOs().isEmpty()) {
            achievements = user.getAchievementDOs().stream().map(AchievementDTO::fromEntity).collect(Collectors.toList());
        }

        return MentorVerificationItemDTO.builder()
                .requestId(HashIdUtil.encode(approval.getRequestedId()))
                .userId(HashIdUtil.encode(user.getUserId()))
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .phoneNumber(user.getMobileNumber())
                .profileImageUrl(profileUrl)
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
                .status(approval.getStatus() != null ? approval.getStatus() : "PENDING")
                .requestedAt(approval.getRequestedTime())
                .reviewedAt(approval.getReviewedTime())
                .reviewedByAdmin(approval.getReviewedByAdminEmail())
                .remarks(approval.getRemarks())
                .isMentorVerified(user.isMentorVerified())
                .skills(skills)
                .experiences(experiences)
                .educations(educations)
                .achievements(achievements)
                .build();
    }
}
