package com.jobSifarish.admin.service.impl;

import com.jobSifarish.admin.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.admin.dto.*;
import com.jobSifarish.admin.service.AdminUserServices;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.enums.Role;
import com.jobSifarish.enums.UserStatus;
import com.jobSifarish.security.CustomUserDetails;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.user.dao.ReportUserDAO;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.dao.UserFriendDAO;
import com.jobSifarish.user.dao.UserRatingDAO;
import com.jobSifarish.user.dto.*;
import com.jobSifarish.user.entity.*;
import com.jobSifarish.user.service.RefreshTokenService;
import com.jobSifarish.user.service.UserService;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.CommonUtils;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.JwtUtils;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserServicesImpl implements AdminUserServices {

    private final UserDAO userDAO;
    private final UserRatingDAO userRatingDAO;
    private final ReportUserDAO reportUserDAO;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtil;
    private final RefreshTokenService refreshTokenService;
    private final LiveSessionDAO liveSessionDAO;
    private final UserFriendDAO userFriendDAO;

    // =========================================================================
    // 1. MODERNIZED ADMIN AUTHENTICATION & ONBOARDING
    // =========================================================================

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<LoginResponse>> adminLogin(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmailAddress(), request.getPassword())
            );

            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
            UserDO userDO = userDetails.getUserDO();

            if (userDO.getUserRole() != Role.ADMIN && userDO.getUserRole() != Role.MODERATOR) {
                log.warn("Unauthorized admin login attempt by non-admin: {}", request.getEmailAddress());
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, "Access denied: Account does not have administrator privileges"));
            }

            if (userDO.isUserBlocked()) {
                log.warn("Blocked admin attempted login: {}", request.getEmailAddress());
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, "Administrator account has been blocked or suspended"));
            }

            String jwt = jwtUtil.generateToken(userDetails);
            RefreshTokenDO refreshToken = refreshTokenService.createRefreshToken(userDO);
            UserProfileDTO profileDTO = UserProfileDTO.fromEntity(userDO);

            LoginResponse loginResponse = LoginResponse.builder()
                    .authorizationToken(jwt)
                    .refreshToken(refreshToken.getToken())
                    .user(profileDTO)
                    .build();

            log.info("Administrator {} authenticated successfully", request.getEmailAddress());
            return ResponseEntity.ok(ApiResponse.success(200, "Admin login successful", loginResponse));

        } catch (UsernameNotFoundException | BadCredentialsException e) {
            log.warn("Admin login failed for {}: Invalid credentials", request.getEmailAddress());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Invalid administrator email or password"));
        } catch (Exception e) {
            log.error("Unexpected error during admin login: {}", request.getEmailAddress(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, e.getMessage() != null ? e.getMessage() : "Admin authentication error"));
        }
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> adminSignup(AdminSignupRequestDTO request) {
        try {
            UserDO existing = userDAO.findByEmailAddress(request.getEmail().trim().toLowerCase());
            if (existing != null) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(ApiResponse.error(409, "User with email " + request.getEmail() + " is already registered"));
            }

            Role assignedRole = request.getRole() != null ? request.getRole() : Role.ADMIN;

            UserDO adminUser = new UserDO();
            adminUser.setFullName(request.getFullName().trim());
            adminUser.setEmailAddress(request.getEmail().trim().toLowerCase());
            adminUser.setPassword(passwordEncoder.encode(request.getPassword()));
            adminUser.setMobileNumber(request.getPhoneNumber() != null ? request.getPhoneNumber().trim() : null);
            adminUser.setUserRole(assignedRole);
            adminUser.setEmailVerified(true);
            adminUser.setUserBlocked(false);
            adminUser.setAvailableForSession(false);
            adminUser.setMentorVerified(assignedRole == Role.ADMIN);
            adminUser.setUserStatus(UserStatus.OFFLINE);
            adminUser.setJobProfileName("Administrator");

            UserDO savedAdmin = userDAO.save(adminUser);
            AdminUserSummaryDTO summary = mapToSummary(savedAdmin);

            log.info("Admin user {} provisioned successfully with role {}", savedAdmin.getEmailAddress(), assignedRole);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(201, "Admin user registered successfully", summary));

        } catch (Exception e) {
            log.error("Failed to register admin user: {}", request.getEmail(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error provisioning administrator account: " + e.getMessage()));
        }
    }

    // =========================================================================
    // 2. MODERNIZED NORMAL USER DIRECTORY & 360° PROFILES
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AdminUserSummaryDTO>>> getUsers(
            String query,
            String role,
            String status,
            Boolean mentorVerified,
            Boolean emailVerified,
            String sortBy,
            String sortDir,
            int pageNo,
            int noOfRecords) {
        try {
            int pageSize = noOfRecords > 0 ? Math.min(noOfRecords, 100) : 10;
            int pageIndex = Math.max(0, pageNo > 0 ? pageNo - 1 : 0);

            // Dynamic sorting
            String safeSortField = "userId";
            if ("fullName".equalsIgnoreCase(sortBy) || "name".equalsIgnoreCase(sortBy)) {
                safeSortField = "fullName";
            } else if ("email".equalsIgnoreCase(sortBy)) {
                safeSortField = "emailAddress";
            } else if ("rating".equalsIgnoreCase(sortBy) || "overallRating".equalsIgnoreCase(sortBy)) {
                safeSortField = "overAllRating";
            } else if ("createdAt".equalsIgnoreCase(sortBy) || "registration".equalsIgnoreCase(sortBy)) {
                safeSortField = "userId";
            }
            Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
            Pageable pageable = PageRequest.of(pageIndex, pageSize, Sort.by(direction, safeSortField));

            Specification<UserDO> spec = (root, q, cb) -> {
                List<Predicate> predicates = new ArrayList<>();

                // STRICT FILTER: Exclude internal ADMIN accounts from normal user directory
                predicates.add(cb.notEqual(root.get("userRole"), Role.ADMIN));

                // Keyword search across full name, email, city, headline
                if (query != null && !query.trim().isEmpty()) {
                    String pattern = "%" + query.trim().toLowerCase() + "%";
                    Predicate namePred = cb.like(cb.lower(root.get("fullName")), pattern);
                    Predicate emailPred = cb.like(cb.lower(root.get("emailAddress")), pattern);
                    Predicate phonePred = cb.like(cb.lower(root.get("mobileNumber")), pattern);
                    Predicate headlinePred = cb.like(cb.lower(root.get("jobProfileName")), pattern);
                    Predicate cityPred = cb.like(cb.lower(root.get("city")), pattern);
                    Predicate statePred = cb.like(cb.lower(root.get("state")), pattern);
                    Predicate countryPred = cb.like(cb.lower(root.get("country")), pattern);
                    predicates.add(cb.or(namePred, emailPred, phonePred, headlinePred, cityPred, statePred, countryPred));
                }

                // Normal role filter (USER, RECRUITER, MODERATOR)
                if (role != null && !role.trim().equalsIgnoreCase("ALL") && !role.trim().equalsIgnoreCase("ADMIN")) {
                    try {
                        Role roleEnum = Role.fromString(role.trim());
                        predicates.add(cb.equal(root.get("userRole"), roleEnum));
                    } catch (IllegalArgumentException ignored) {
                    }
                }

                // Account status filter
                if (status != null && !status.trim().equalsIgnoreCase("ALL")) {
                    String s = status.trim().toUpperCase();
                    if ("BLOCKED".equals(s)) {
                        predicates.add(cb.isTrue(root.get("isUserBlocked")));
                    } else if ("ACTIVE".equals(s)) {
                        predicates.add(cb.isFalse(root.get("isUserBlocked")));
                        predicates.add(cb.isFalse(root.get("isDeleted")));
                    } else if ("REPORTED".equals(s)) {
                        Subquery<Long> subquery = q.subquery(Long.class);
                        Root<ReportUserDO> reportRoot = subquery.from(ReportUserDO.class);
                        subquery.select(reportRoot.get("reportedToUserDO").get("userId"));
                        predicates.add(root.get("userId").in(subquery));
                    } else if ("DELETED".equals(s)) {
                        predicates.add(cb.isTrue(root.get("isDeleted")));
                    }
                }

                // Mentor verification filter
                if (mentorVerified != null) {
                    predicates.add(cb.equal(root.get("mentorVerified"), mentorVerified));
                }

                // Email verification filter
                if (emailVerified != null) {
                    predicates.add(cb.equal(root.get("isEmailVerified"), emailVerified));
                }

                return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
            };

            Page<UserDO> userPage = userDAO.findAll(spec, pageable);
            List<AdminUserSummaryDTO> summaryList = userPage.getContent().stream()
                    .map(this::mapToSummary)
                    .collect(Collectors.toList());

            PageMetadata pageMetadata = PageMetadata.builder()
                    .pageNo(pageNo > 0 ? pageNo : 1)
                    .noOfRecords(pageSize)
                    .totalPages(userPage.getTotalPages())
                    .totalRecords(userPage.getTotalElements())
                    .build();

            return ResponseEntity.ok(ApiResponse.success(200, "Normal users retrieved successfully", summaryList, pageMetadata));

        } catch (Exception e) {
            log.error("Failed to retrieve admin user list: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Failed to fetch user list: " + e.getMessage()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> getUserDetail(String identifier) {
        UserDO user = resolveUserByIdentifier(identifier);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found with identifier: " + identifier));
        }

        AdminUserDetailDTO detailDTO = mapToDetail(user);
        return ResponseEntity.ok(ApiResponse.success(200, "User profile retrieved successfully", detailDTO));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> updateUserStatus(
            String identifier, AdminUserStatusUpdateRequestDTO request) {
        UserDO user = resolveUserByIdentifier(identifier);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found with identifier: " + identifier));
        }

        boolean previousStatus = user.isUserBlocked();
        if (request.getIsBlocked() != null) {
            user.setUserBlocked(request.getIsBlocked());
        }
        if (request.getIsDeleted() != null) {
            user.setDeleted(request.getIsDeleted());
            user.setDeletedAt(request.getIsDeleted() ? System.currentTimeMillis() : null);
        }
        userDAO.save(user);

        log.info("Admin updated user {} status: blocked={}, deleted={}. Remarks: {}",
                user.getEmailAddress(), user.isUserBlocked(), user.isDeleted(), request.getRemarks());

        AdminUserSummaryDTO summary = mapToSummary(user);
        return ResponseEntity.ok(ApiResponse.success(200, "User account status updated successfully", summary));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> softDeleteUser(String identifier, String remarks) {
        UserDO user = resolveUserByIdentifier(identifier);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found with identifier: " + identifier));
        }

        user.setDeleted(true);
        user.setDeletedAt(System.currentTimeMillis());
        userDAO.save(user);

        log.info("Admin soft-deleted user {}. Remarks: {}", user.getEmailAddress(), remarks);
        AdminUserSummaryDTO summary = mapToSummary(user);
        return ResponseEntity.ok(ApiResponse.success(200, "User account successfully soft-deleted", summary));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserSummaryDTO>> restoreUser(String identifier, String remarks) {
        UserDO user = resolveUserByIdentifier(identifier);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found with identifier: " + identifier));
        }

        user.setDeleted(false);
        user.setDeletedAt(null);
        userDAO.save(user);

        log.info("Admin restored user {}. Remarks: {}", user.getEmailAddress(), remarks);
        AdminUserSummaryDTO summary = mapToSummary(user);
        return ResponseEntity.ok(ApiResponse.success(200, "User account successfully restored", summary));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> updateUserProfile(
            String identifier, AdminUserProfileUpdateRequestDTO request) {
        UserDO user = resolveUserByIdentifier(identifier);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found with identifier: " + identifier));
        }

        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName().trim());
        }
        if (request.getPhoneNumber() != null) {
            user.setMobileNumber(request.getPhoneNumber().trim());
        }
        if (request.getHeadline() != null) {
            user.setJobProfileName(request.getHeadline().trim());
        }
        if (request.getAboutMe() != null) {
            user.setAboutMe(request.getAboutMe().trim());
        }
        if (request.getCity() != null) {
            user.setCity(request.getCity().trim());
        }
        if (request.getState() != null) {
            user.setState(request.getState().trim());
        }
        if (request.getCountry() != null) {
            user.setCountry(request.getCountry().trim());
        }
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress().trim());
        }
        if (request.getLinkedinUrl() != null) {
            user.setLinkedinUrl(request.getLinkedinUrl().trim());
        }
        if (request.getGithubUrl() != null) {
            user.setGithubUrl(request.getGithubUrl().trim());
        }
        if (request.getPortfolioUrl() != null) {
            user.setPortfolioUrl(request.getPortfolioUrl().trim());
        }
        if (request.getTwitterUrl() != null) {
            user.setTwitterUrl(request.getTwitterUrl().trim());
        }
        if (request.getRole() != null) {
            user.setUserRole(request.getRole());
        }
        if (request.getIsMentorVerified() != null) {
            user.setMentorVerified(request.getIsMentorVerified());
        }
        if (request.getIsBlocked() != null) {
            user.setUserBlocked(request.getIsBlocked());
        }

        UserDO savedUser = userDAO.save(user);
        log.info("Admin updated profile details for user: {}", savedUser.getEmailAddress());

        AdminUserDetailDTO detailDTO = mapToDetail(savedUser);
        return ResponseEntity.ok(ApiResponse.success(200, "User profile updated successfully", detailDTO));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> getAdminSelfProfile(HttpServletRequest request) {
        if (request.getUserPrincipal() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Unauthorized: Authentication required"));
        }
        String email = request.getUserPrincipal().getName();
        UserDO adminUser = userDAO.findByEmailAddressVerified(email);
        if (adminUser == null) {
            adminUser = userDAO.findByEmailAddress(email);
        }
        if (adminUser == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Administrator profile not found"));
        }

        AdminUserDetailDTO detailDTO = mapToDetail(adminUser);
        return ResponseEntity.ok(ApiResponse.success(200, "Admin profile retrieved", detailDTO));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserDetailDTO>> updateAdminSelfProfile(
            HttpServletRequest request, AdminUserProfileUpdateRequestDTO dto) {
        if (request.getUserPrincipal() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Unauthorized: Authentication required"));
        }
        String email = request.getUserPrincipal().getName();
        UserDO adminUser = userDAO.findByEmailAddressVerified(email);
        if (adminUser == null) {
            adminUser = userDAO.findByEmailAddress(email);
        }
        if (adminUser == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Administrator profile not found"));
        }

        if (dto.getFullName() != null && !dto.getFullName().isBlank()) {
            adminUser.setFullName(dto.getFullName().trim());
        }
        if (dto.getPhoneNumber() != null) {
            adminUser.setMobileNumber(dto.getPhoneNumber().trim());
        }
        if (dto.getHeadline() != null) {
            adminUser.setJobProfileName(dto.getHeadline().trim());
        }
        if (dto.getAboutMe() != null) {
            adminUser.setAboutMe(dto.getAboutMe().trim());
        }
        if (dto.getCity() != null) {
            adminUser.setCity(dto.getCity().trim());
        }
        if (dto.getState() != null) {
            adminUser.setState(dto.getState().trim());
        }
        if (dto.getCountry() != null) {
            adminUser.setCountry(dto.getCountry().trim());
        }

        UserDO saved = userDAO.save(adminUser);
        AdminUserDetailDTO detailDTO = mapToDetail(saved);
        return ResponseEntity.ok(ApiResponse.success(200, "Admin profile updated successfully", detailDTO));
    }

    // =========================================================================
    // DTO MAPPERS & UTILITY METHODS
    // =========================================================================

    private UserDO resolveUserByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        String clean = identifier.trim();

        // Check if email format
        if (clean.contains("@")) {
            UserDO user = userDAO.findByEmailAddressVerified(clean);
            return user != null ? user : userDAO.findByEmailAddress(clean);
        }

        // Try decoding 36-char encrypted UUID or numeric ID
        Long userId = HashIdUtil.decodeOrParse(clean);
        if (userId != null) {
            return userDAO.findById(userId).orElse(null);
        }

        return null;
    }

    private AdminUserSummaryDTO mapToSummary(UserDO user) {
        int reportsCount = user.getReportedTOUserDO() != null ? user.getReportedTOUserDO().size() : 0;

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

        return AdminUserSummaryDTO.builder()
                .userId(HashIdUtil.encode(user.getUserId()))
                .numericId(user.getUserId())
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .phoneNumber(user.getMobileNumber())
                .role(user.getUserRole())
                .profileImageUrl(profileUrl)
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
                .build();
    }

    private AdminUserDetailDTO mapToDetail(UserDO user) {
        int reportsCount = user.getReportedTOUserDO() != null ? user.getReportedTOUserDO().size() : 0;
        int ratingsCount = user.getRatedForUserDOList() != null ? user.getRatedForUserDOList().size() : 0;
        int jobsPosted = user.getJobDOList() != null ? user.getJobDOList().size() : 0;
        int jobsApplied = user.getJobAppliedBy() != null ? user.getJobAppliedBy().size() : 0;

        int totalConnections = 0;
        if (userFriendDAO != null) {
            try {
                totalConnections = userFriendDAO.getFriendCount(user);
            } catch (Exception ignored) {
            }
        }

        int hostedSessions = 0;
        int bookedSessions = 0;
        if (liveSessionDAO != null) {
            try {
                List<?> hosted = liveSessionDAO.findByProvider(user);
                hostedSessions = hosted != null ? hosted.size() : 0;
                List<?> booked = liveSessionDAO.findByLearner(user);
                bookedSessions = booked != null ? booked.size() : 0;
            } catch (Exception ignored) {
            }
        }

        // Skills mapping
        List<SkillDTO> skills = Collections.emptyList();
        if (user.getSkillSetDOs() != null && !user.getSkillSetDOs().isEmpty()) {
            skills = user.getSkillSetDOs().stream()
                    .map(SkillDTO::fromEntity)
                    .collect(Collectors.toList());
        }

        // Education mapping
        List<EducationDTO> educations = Collections.emptyList();
        if (user.getEducationDetailList() != null && !user.getEducationDetailList().isEmpty()) {
            educations = user.getEducationDetailList().stream()
                    .map(EducationDTO::fromEntity)
                    .collect(Collectors.toList());
        }

        // Experience mapping
        List<ExperienceDTO> experiences = Collections.emptyList();
        if (user.getProfessionalDOs() != null && !user.getProfessionalDOs().isEmpty()) {
            experiences = user.getProfessionalDOs().stream()
                    .map(ExperienceDTO::fromEntity)
                    .collect(Collectors.toList());
        }

        // Achievements mapping
        List<AchievementDTO> achievements = Collections.emptyList();
        if (user.getAchievementDOs() != null && !user.getAchievementDOs().isEmpty()) {
            achievements = user.getAchievementDOs().stream()
                    .map(AchievementDTO::fromEntity)
                    .collect(Collectors.toList());
        }

        // Ratings & reviews mapping
        List<RatingReviewDTO> ratings = Collections.emptyList();
        if (userRatingDAO != null) {
            try {
                List<UserRatingDO> ratingDOList = userRatingDAO.getRemarkListForUser(user);
                if (ratingDOList != null) {
                    ratings = ratingDOList.stream()
                            .map(RatingReviewDTO::fromEntity)
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }
        }

        // Abuse & violation reports against this user
        List<ReportDetailsDTO> reports = Collections.emptyList();
        if (reportUserDAO != null) {
            try {
                List<ReportUserDO> reportDOList = reportUserDAO.getUserReportedList(user);
                if (reportDOList != null) {
                    reports = reportDOList.stream()
                            .map(r -> ReportDetailsDTO.fromEntity(r, false))
                            .collect(Collectors.toList());
                }
            } catch (Exception ignored) {
            }
        }

        // Profile & cover image URLs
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

        String coverUrl = user.getCoverImageUrl();
        try {
            if (coverUrl != null && !coverUrl.isBlank()) {
                String signed = AWSS3Utils.getS3DownloadUrl(coverUrl);
                if (signed != null) {
                    coverUrl = signed;
                }
            }
        } catch (Exception ignored) {
        }

        // Completeness calculation
        int completeness = calculateCompleteness(user, skills, educations, experiences, achievements);

        return AdminUserDetailDTO.builder()
                .userId(HashIdUtil.encode(user.getUserId()))
                .numericId(user.getUserId())
                .fullName(user.getFullName())
                .email(user.getEmailAddress())
                .phoneNumber(user.getMobileNumber())
                .role(user.getUserRole())
                .profileImageUrl(profileUrl)
                .coverImageUrl(coverUrl)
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
                .profileCompleteness(completeness)
                .overallRating(user.getOverAllRating())
                .ratingsCount(ratingsCount)
                .reportCount(reportsCount)
                .totalConnections(totalConnections)
                .hostedSessionsCount(hostedSessions)
                .bookedSessionsCount(bookedSessions)
                .jobsPostedCount(jobsPosted)
                .jobsAppliedCount(jobsApplied)
                .skills(skills)
                .educations(educations)
                .experiences(experiences)
                .achievements(achievements)
                .ratings(ratings)
                .reports(reports)
                .build();
    }

    private int calculateCompleteness(
            UserDO userDO,
            List<SkillDTO> skills,
            List<EducationDTO> education,
            List<ExperienceDTO> experiences,
            List<AchievementDTO> achievements) {
        int score = 0;
        if (userDO.getProfileImageUrl() != null && !userDO.getProfileImageUrl().isBlank()) score += 15;
        if (userDO.getCoverImageUrl() != null && !userDO.getCoverImageUrl().isBlank()) score += 5;
        if (userDO.getJobProfileName() != null && !userDO.getJobProfileName().isBlank()) score += 10;
        if ((userDO.getCity() != null && !userDO.getCity().isBlank()) ||
                (userDO.getState() != null && !userDO.getState().isBlank()) ||
                (userDO.getCountry() != null && !userDO.getCountry().isBlank())) score += 10;
        if (userDO.getAboutMe() != null && !userDO.getAboutMe().isBlank()) score += 10;
        if (userDO.getMobileNumber() != null && !userDO.getMobileNumber().isBlank()) score += 5;
        if (education != null && !education.isEmpty()) score += 15;
        if (experiences != null && !experiences.isEmpty()) score += 15;
        if (skills != null && !skills.isEmpty()) {
            score += Math.min(skills.size() * 3, 10);
        }
        if (achievements != null && !achievements.isEmpty()) score += 5;
        return Math.min(score, 100);
    }

}
