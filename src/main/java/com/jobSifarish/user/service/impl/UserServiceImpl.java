package com.jobSifarish.user.service.impl;

import com.jobSifarish.admin.dao.RequestedUserForLiveSessionApprovalDAO;
import com.jobSifarish.dto.dashboard.DashboardCountsResponse;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.dto.response.PageMetadata;
import com.jobSifarish.enums.ConnectionStatus;
import com.jobSifarish.enums.Role;
import com.jobSifarish.enums.UserStatus;
import com.jobSifarish.exception.AccountBlockedException;
import com.jobSifarish.exception.AccountNotVerifiedException;
import com.jobSifarish.job.dao.ApplyJobDAO;
import com.jobSifarish.job.service.JobService;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.notification.dao.NotificationDAO;
import com.jobSifarish.notification.entity.NotificationDO;
import com.jobSifarish.notification.enums.NotificationType;
import com.jobSifarish.notification.event.NotificationEventPublisher;
import com.jobSifarish.payment.entity.PaymentDO;
import com.jobSifarish.security.CustomUserDetails;
import com.jobSifarish.security.UserAuthContext;
import com.jobSifarish.service.EmailService;
import com.jobSifarish.service.thread.CallableThreadExecutor;
import com.jobSifarish.session.dao.LiveSessionDAO;
import com.jobSifarish.session.entity.LiveSessionDO;
import com.jobSifarish.session.enums.SessionStatus;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.specification.UserSpecification;
import com.jobSifarish.user.dao.*;
import com.jobSifarish.user.dto.*;
import com.jobSifarish.user.entity.*;
import com.jobSifarish.user.service.MyUserDetailService;
import com.jobSifarish.user.service.RefreshTokenService;
import com.jobSifarish.user.service.UserCacheService;
import com.jobSifarish.user.service.UserService;
import com.jobSifarish.util.AWSS3Utils;
import com.jobSifarish.util.CommonUtils;
import com.jobSifarish.util.HashIdUtil;
import com.jobSifarish.util.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final Map<String, Set<String>> METRO_CLUSTERS = Map.of(
            "delhi-ncr", Set.of("noida", "greater noida", "delhi", "new delhi", "gurugram", "gurgaon", "faridabad", "ghaziabad"),
            "mumbai-mmr", Set.of("mumbai", "navi mumbai", "thane", "kalyan", "panvel", "dombivli"),
            "bengaluru", Set.of("bengaluru", "bangalore", "whitefield", "electronic city"),
            "hyderabad", Set.of("hyderabad", "secunderabad", "cyberabad", "gachibowli", "hitec city"),
            "pune", Set.of("pune", "pimpri-chinchwad", "hinjawadi", "pcmc"),
            "kolkata", Set.of("kolkata", "howrah", "salt lake"),
            "chennai", Set.of("chennai", "tambaram")
    );

    private final AuthenticationManager authenticationManager;
    private final MyUserDetailService userDetailService;
    private final JwtUtils jwtUtil;
    private final UserDAO userDAO;
    private final VideoDAO videoDAO;
    private final PasswordEncoder passwordEncoder;
    private final UserFriendDAO userFriendDAO;
    private final NotificationDAO notificationDAO;
    private final SkillSetDAO skillDAO;
    private final AchievementDAO achievementDAO;
    private final ProjectDAO projectDAO;
    private final ProfessionalDAO professionalDAO;
    private final EducationDAO educationDetailDAO;
    private final UserRatingDAO userRatingDAO;
    private final ReportUserDAO reportUserDAO;
    private final ReportDiscussionDAO reportDiscussionDAO;
    private final RequestedUserForLiveSessionApprovalDAO sessionApprovalDAO;
    private final PermissionDAO permissionDAO;
    private final EmailService emailService;
    private final PendingUserRegistrationDAO pendingRegistrationDAO;
    private final CallableThreadExecutor threadExecutor;
    private final UserAuthContext userAuthContext;
    private final MessageDAO messageDAO;
    private final ApplyJobDAO applyJobDAO;
    private final com.jobSifarish.job.dao.JobDAO jobDAO;
    private final RefreshTokenService refreshTokenService;
    private final UserBlockDAO userBlockDAO;
    private final UserSuggestionDismissedDAO userSuggestionDismissedDAO;
    private final LiveSessionDAO liveSessionDAO;
    @Autowired(required = false)
    private UserCacheService userCacheService;

    @Autowired
    @Lazy
    private JobService jobService;

    @Autowired(required = false)
    private NotificationEventPublisher eventPublisher;

    // ==========================================
    // Safe Helpers
    // ==========================================
    private String getS3UrlSafe(String s3Key) {
        if (StringUtils.isBlank(s3Key)) {
            return null;
        }
        try {
            return AWSS3Utils.getS3DownloadUrl(s3Key);
        } catch (Exception e) {
            return null;
        }
    }

    private void mapEducationDetails(EducationDetailDO education, EducationRequest request) {
        education.setEducationType(request.getEducationType());
        education.setSchoolName(request.getSchoolName());
        education.setScoredMarks(request.getScoredMarks());
        education.setTotalMarks(request.getTotalMarks());
        education.setBoardName(request.getBoardName());
        education.setLocation(request.getLocation());
        education.setEducationTypeStream(request.getEducationTypeStream());
        education.setSessionStart(request.getSessionStart());
        education.setSessionEnd(request.getSessionEnd());
    }

    private void mapExperienceDetails(ProfessionalDO prof, ExperienceRequest request) {
        prof.setCompanyName(request.getCompanyName());
        prof.setDesignation(request.getDesignation());
        prof.setJoinedFrom(request.getJoinedFrom());
        prof.setToDate(request.getToDate());
        prof.setJoiningType(request.getJoiningType());
        prof.setLocation(request.getLocation());
        prof.setDescription(request.getDescription());
    }

    private void mapProjectDetails(ProjectDO project, ProjectRequest request) {
        if (StringUtils.isNotBlank(request.getProjectName())) {
            project.setProjectName(request.getProjectName().trim());
        }
        if (request.getFromDate() != null) {
            project.setFromDate(request.getFromDate());
        }
        if (request.getToDate() != null) {
            project.setToDate(request.getToDate());
        }
        if (request.getDescription() != null) {
            project.setDiscription(request.getDescription().trim());
        }
        if (request.getTechUsed() != null) {
            project.setTechUsed(request.getTechUsed().trim());
        }
        if (request.getProjectProdUrl() != null) {
            project.setProjectProdUrl(request.getProjectProdUrl().trim());
        }
        if (request.getRolePlayed() != null) {
            project.setRolePlayed(request.getRolePlayed().trim());
        }
    }

    // ==========================================
    // Authentication & Registration APIs
    // ==========================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<ApiResponse<Void>> signup(SignupRequest registerUser) {
        if (!registerUser.getPassword().equals(registerUser.getConfirmPassword())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Password and Confirm Password do not match"));
        }
        String email = registerUser.getEmailAddress().trim().toLowerCase();
        if (userDAO.findByEmailAddressVerified(email) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CONFLICT", "Email is already registered and verified. Please log in."));
        }
        if (StringUtils.isNotBlank(registerUser.getMobileNumber()) && userDAO.existsByMobileNumber(registerUser.getMobileNumber().trim())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CONFLICT", "Mobile number is already registered. Please log in or use another number."));
        }
        int otp = CommonUtils.generateOTP();
        PendingUserRegistrationDO pendingUser = pendingRegistrationDAO.findByEmailAddress(email)
                .orElseGet(() -> PendingUserRegistrationDO.builder()
                        .emailAddress(email)
                        .createdAt(LocalDateTime.now())
                        .otp(otp).build());
        long otpExpireTime = System.currentTimeMillis() + 600000L;
        pendingUser.setFullName(registerUser.getFullName().trim());
        pendingUser.setMobileNumber(registerUser.getMobileNumber().trim());
        pendingUser.setPassword(passwordEncoder.encode(registerUser.getPassword()));
        pendingUser.setOtp(otp);
        pendingUser.setOtpExpireTime(otpExpireTime);
        pendingUser.setCreatedAt(LocalDateTime.now());
        pendingRegistrationDAO.save(pendingUser);
        emailService.sendOtpEmail(email, pendingUser.getFullName(), otp);
        log.info("Signup initiated successfully for email: {}. Verification OTP dispatched.", email);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.messageOnly("Verification OTP has been sent to your email. Please verify to activate your account."));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<LoginResponse>> login(LoginRequest loginRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                    loginRequest.getEmailAddress(), loginRequest.getPassword()));
            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
            UserDO userDO = userDetails.getUserDO();
            String jwt = jwtUtil.generateToken(userDetails);
            RefreshTokenDO refreshToken = refreshTokenService.createRefreshToken(userDO);
            UserProfileDTO profileDTO = UserProfileDTO.fromEntity(userDO);
            LoginResponse loginResponse = LoginResponse.builder()
                    .authorizationToken(jwt)
                    .refreshToken(refreshToken.getToken())
                    .user(profileDTO)
                    .build();
            log.info("User {} logged in successfully.", loginRequest.getEmailAddress());
            return ResponseEntity.ok(ApiResponse.success(200, "Login successful", loginResponse));
        } catch (UsernameNotFoundException | BadCredentialsException e) {
            log.warn("Authentication failed for user: {}", loginRequest.getEmailAddress());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Invalid email address or password"));
        } catch (AccountNotVerifiedException | AccountBlockedException | LockedException e) {
            log.warn("Account access restricted for user: {}", loginRequest.getEmailAddress());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, e.getMessage()));
        } catch (Exception e) {
            log.error("Error during authentication for user: {}", loginRequest.getEmailAddress(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, e.getMessage() != null ? e.getMessage() : "Authentication error"));
        }
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<RefreshTokenResponse>> refreshToken(RefreshTokenRequest request) {
        RefreshTokenDO token = refreshTokenService.findByToken(request.getRefreshToken().trim());
        token = refreshTokenService.verifyExpiration(token);
        UserDO user = token.getUser();
        String newAccessToken = jwtUtil.generateToken(user.getEmailAddress());
        RefreshTokenResponse response = RefreshTokenResponse.builder()
                .authorizationToken(newAccessToken)
                .refreshToken(token.getToken())
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Token refreshed successfully", response));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> logout(RefreshTokenRequest request) {
        if (request != null && request.getRefreshToken() != null && !request.getRefreshToken().isBlank()) {
            refreshTokenService.deleteByToken(request.getRefreshToken().trim());
        } else {
            try {
                UserDO currentUser = userAuthContext.getAuthenticatedUser();
                refreshTokenService.deleteByUser(currentUser);
            } catch (Exception ignored) {
            }
        }
        return ResponseEntity.ok(ApiResponse.messageOnly(200, "Logged out successfully"));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<DashboardCountsResponse>> getDashboardCounts() {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int friendCount = userFriendDAO.getFriendCount(currentUser);
        int pendingRequestCount = userFriendDAO.getRequestReceivedCount(currentUser);
        int unreadNotificationCount = notificationDAO.getUnReadNotificationCount(currentUser.getUserId());
        int unreadMessageCount = messageDAO.getUnReadMessageCount(currentUser);
        int appliedJobs = applyJobDAO.appliedJobCount(currentUser.getEmailAddress());

        Integer totalSession = null;
        Integer completedSession = null;
        Integer pendingSession = null;
        Double totalEarning = null;
        Double pendingAmount = null;
        Double recievedAmount = null;
        Double processingAmount = null;

        if (liveSessionDAO != null) {
            try {
                List<LiveSessionDO> sessions = liveSessionDAO.findByProvider(currentUser);
                if (sessions != null && !sessions.isEmpty()) {
                    totalSession = sessions.size();
                    int compCount = 0;
                    int pendCount = 0;
                    double recAmt = 0.0;
                    double procAmt = 0.0;
                    double pendAmt = 0.0;

                    for (LiveSessionDO s : sessions) {
                        double gross = s.getTotalAmount() != null ? s.getTotalAmount() : 0.0;
                        PaymentDO p = s.getPayment();
                        double commPct = (p != null && p.getPlatformCommissionPercentage() != null) ? p.getPlatformCommissionPercentage() : (currentUser.getCustomCommissionPercentage() != null ? currentUser.getCustomCommissionPercentage() : 10.0);
                        double commAmt = (p != null && p.getPlatformCommissionAmount() != null && p.getPlatformCommissionAmount() > 0)
                                ? p.getPlatformCommissionAmount()
                                : Math.round(gross * (commPct / 100.0) * 100.0) / 100.0;
                        double net = (p != null && p.getNetPayoutAmount() != null && p.getNetPayoutAmount() > 0)
                                ? p.getNetPayoutAmount()
                                : Math.max(0.0, Math.round((gross - commAmt) * 100.0) / 100.0);

                        if (s.getStatus() == SessionStatus.COMPLETED) {
                            compCount++;
                            String recStatus = p != null ? p.getPaymentReceivingStatus() : null;
                            if ("DISBURSED".equalsIgnoreCase(recStatus) || "PAYMENT_RECEIVED".equalsIgnoreCase(recStatus) || "Completed".equalsIgnoreCase(recStatus)) {
                                recAmt += net;
                            } else {
                                procAmt += net;
                            }
                        } else if (s.getStatus() == SessionStatus.CONFIRMED || s.getStatus() == SessionStatus.RESCHEDULE_REQUESTED || s.getStatus() == SessionStatus.ACCEPTED) {
                            pendCount++;
                            pendAmt += gross;
                        }
                    }

                    completedSession = compCount;
                    pendingSession = pendCount;
                    recievedAmount = Math.round(recAmt * 100.0) / 100.0;
                    processingAmount = Math.round(procAmt * 100.0) / 100.0;
                    pendingAmount = Math.round(pendAmt * 100.0) / 100.0;
                    totalEarning = Math.round((recAmt + procAmt) * 100.0) / 100.0;
                } else if (currentUser.isMentorVerified() || currentUser.isAvailableForSession()) {
                    totalSession = 0;
                    completedSession = 0;
                    pendingSession = 0;
                    totalEarning = 0.0;
                    pendingAmount = 0.0;
                    recievedAmount = 0.0;
                    processingAmount = 0.0;
                }
            } catch (Exception e) {
                log.warn("Error calculating dashboard session/earning metrics for user {}: {}", currentUser.getUserId(), e.getMessage());
            }
        }

        DashboardCountsResponse summary = DashboardCountsResponse.builder()
                .totalConnections(friendCount)
                .pendingConnectionRequests(pendingRequestCount)
                .unreadNotifications(unreadNotificationCount)
                .unreadMessages(unreadMessageCount)
                .appliedJobsCount(appliedJobs)
                .totalSession(totalSession)
                .completedSession(completedSession)
                .pendingSession(pendingSession)
                .totalEarning(totalEarning)
                .pendingAmount(pendingAmount)
                .receivedAmount(recievedAmount)
                .recievedAmount(recievedAmount)
                .processingAmount(processingAmount)
                .build();
        return ResponseEntity.ok(ApiResponse.success("Dashboard counts fetched successfully", summary));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<ApiResponse<Void>> sendOtp(OtpSendRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase();
        if (userDAO.findByEmailAddressVerified(email) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CONFLICT", "Email is already registered and verified. Please log in."));
        }
        Optional<PendingUserRegistrationDO> pendingOpt = pendingRegistrationDAO.findByEmailAddress(email);
        if (pendingOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "No pending registration found for this email. Please sign up first."));
        }
        PendingUserRegistrationDO pendingUser = pendingOpt.get();
        long now = System.currentTimeMillis();
        long windowDuration = 3600_000L;
        long cooldownDuration = 120_000L;
        if (pendingUser.getOtpWindowStartTime() == null || (now - pendingUser.getOtpWindowStartTime()) > windowDuration) {
            pendingUser.setOtpWindowStartTime(now);
            pendingUser.setOtpRequestCount(0);
        }
        if (pendingUser.getOtpRequestCount() >= 6) {
            long remainingWindowMs = windowDuration - (now - pendingUser.getOtpWindowStartTime());
            long remainingMinutes = Math.max(1, TimeUnit.MILLISECONDS.toMinutes(remainingWindowMs));
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("RATE_LIMIT_EXCEEDED",
                            "You have reached the maximum limit of 6 OTP requests. Please try again in " + remainingMinutes + " minute(s)."));
        }
        if (pendingUser.getLastOtpSentAt() != null) {
            long elapsedSinceLastOtp = now - pendingUser.getLastOtpSentAt();
            if (elapsedSinceLastOtp < cooldownDuration) {
                long remainingSeconds = TimeUnit.MILLISECONDS.toSeconds(cooldownDuration - elapsedSinceLastOtp);
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(ApiResponse.error("TOO_MANY_REQUESTS",
                                "Please wait " + remainingSeconds + " second(s) before requesting another OTP."));
            }
        }
        int otp = CommonUtils.generateOTP();
        long otpExpireTime = now + 600_000L;
        pendingUser.setOtp(otp);
        pendingUser.setOtpExpireTime(otpExpireTime);
        pendingUser.setLastOtpSentAt(now);
        pendingUser.setOtpRequestCount(pendingUser.getOtpRequestCount() + 1);
        pendingRegistrationDAO.save(pendingUser);
        emailService.sendOtpEmail(email, pendingUser.getFullName(), otp);
        log.info("OTP resent to email: {}. Attempt count in current window: {}", email, pendingUser.getOtpRequestCount());
        return ResponseEntity.ok(ApiResponse.messageOnly("A new verification OTP has been sent to your email."));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<ApiResponse<LoginResponse>> validateOtp(OtpValidateRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase();
        if (userDAO.findByEmailAddressVerified(email) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CONFLICT", "Account is already verified. Please log in."));
        }
        Optional<PendingUserRegistrationDO> pendingOpt = pendingRegistrationDAO.findByEmailAddress(email);
        if (pendingOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "No pending registration found for this email. Please sign up first."));
        }
        PendingUserRegistrationDO pendingUser = pendingOpt.get();
        long now = System.currentTimeMillis();
        if (pendingUser.getOtpExpireTime() != null && now > pendingUser.getOtpExpireTime()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("OTP_EXPIRED", "OTP has expired. Please request a new one."));
        }
        if (pendingUser.getOtp() != request.getOtp()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("INVALID_OTP", "Invalid OTP entered. Please try again."));
        }
        if (StringUtils.isNotBlank(pendingUser.getMobileNumber()) && userDAO.existsByMobileNumber(pendingUser.getMobileNumber().trim())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CONFLICT", "Mobile number is already associated with another registered account."));
        }
        UserDO user = new UserDO();
        user.setEmailAddress(pendingUser.getEmailAddress());
        user.setFullName(pendingUser.getFullName());
        user.setMobileNumber(pendingUser.getMobileNumber());
        user.setPassword(pendingUser.getPassword());
        user.setEmailVerified(true);
        user.setUserRole(Role.USER);
        UserDO savedUser = userDAO.save(user);
        pendingRegistrationDAO.delete(pendingUser);

        UserDetails userDetails = userDetailService.loadUserByUsername(savedUser.getEmailAddress());
        String jwt = jwtUtil.generateToken(userDetails);
        UserProfileDTO profile = UserProfileDTO.fromEntity(savedUser);
        RefreshTokenDO refreshToken = refreshTokenService.createRefreshToken(savedUser);
        LoginResponse loginResponse = LoginResponse.builder()
                .authorizationToken(jwt)
                .refreshToken(refreshToken.getToken())
                .user(profile)
                .build();
        log.info("User promoted successfully: {} (ID: {})", savedUser.getEmailAddress(), savedUser.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Account verified successfully! Welcome to JobSifarish.", loginResponse));
    }

    @Override
    public ResponseEntity<ApiResponse<Boolean>> checkEmailAvailability(ValidateEmailRequest request) {
        String email = request.getEmailAddress().trim().toLowerCase();
        boolean exists = userDAO.findByEmailAddress(email) != null;
        boolean isAvailable = !exists;
        String message = isAvailable ? "Email is available for registration." : "Email is already registered. Please log in.";
        return ResponseEntity.ok(ApiResponse.success(message, isAvailable));
    }

    @Override
    public ResponseEntity<ApiResponse<UserProfileDTO>> getLoggedInUserProfile() {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        return getUserProfileByUserId(String.valueOf(userDO.getUserId()));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<UserProfileDTO>> updateAuthenticatedUserProfile(UpdateProfileRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        if (StringUtils.isNotBlank(request.getFullName())) {
            userDO.setFullName(request.getFullName().trim());
        }
        if (request.getJobProfileName() != null) {
            userDO.setJobProfileName(request.getJobProfileName().trim());
        }
        if (request.getMobileNumber() != null) {
            String newMobile = request.getMobileNumber().trim();
            if (!newMobile.isEmpty()) {
                Optional<UserDO> existingByMobile = userDAO.findByMobileNumber(newMobile);
                if (existingByMobile.isPresent() && !existingByMobile.get().getUserId().equals(userDO.getUserId())) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(ApiResponse.error(409, "Mobile number is already in use by another account"));
                }
            }
            userDO.setMobileNumber(newMobile);
        }
        if (request.getCity() != null) {
            userDO.setCity(request.getCity().trim());
        }
        if (request.getState() != null) {
            userDO.setState(request.getState().trim());
        }
        if (request.getCountry() != null) {
            userDO.setCountry(request.getCountry().trim());
        }
        if (request.getAddress() != null) {
            userDO.setAddress(request.getAddress().trim());
        }
        if (request.getGender() != null) {
            userDO.setGender(request.getGender().trim());
        }
        if (request.getDob() != null) {
            userDO.setDob(request.getDob());
        }
        if (request.getAboutMe() != null) {
            userDO.setAboutMe(request.getAboutMe().trim());
        }
        if (request.getLanguage() != null) {
            userDO.setLanguage(request.getLanguage().trim());
        }
        if (request.getAvailableForSession() != null) {
            userDO.setAvailableForSession(request.getAvailableForSession());
        }
        if (request.getLinkedinUrl() != null) {
            userDO.setLinkedinUrl(request.getLinkedinUrl().trim());
        }
        if (request.getGithubUrl() != null) {
            userDO.setGithubUrl(request.getGithubUrl().trim());
        }
        if (request.getPortfolioUrl() != null) {
            userDO.setPortfolioUrl(request.getPortfolioUrl().trim());
        }
        if (request.getTwitterUrl() != null) {
            userDO.setTwitterUrl(request.getTwitterUrl().trim());
        }
        userDAO.save(userDO);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        log.info("Profile updated successfully for user: {}", userDO.getEmailAddress());
        return getLoggedInUserProfile();
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<UserProfileDTO>> syncSkills(SkillsSyncRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        try {
            skillDAO.deleteSkillByUserId(userDO.getUserId());
        } catch (Exception e) {
            log.error("Error clearing old skills for user: {}", userDO.getUserId(), e);
        }
        if (request.getSkills() != null && !request.getSkills().isEmpty()) {
            List<SkillSetDO> newSkills = request.getSkills().stream()
                    .filter(StringUtils::isNotBlank)
                    .map(s -> {
                        SkillSetDO skill = new SkillSetDO();
                        skill.setSkill(s.trim());
                        skill.setUserDO(userDO);
                        return skill;
                    }).toList();
            skillDAO.saveAll(newSkills);
        }
        return getLoggedInUserProfile();
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<EducationDTO>> addEducation(EducationRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        EducationDetailDO education = new EducationDetailDO();
        education.setUserDO(userDO);
        mapEducationDetails(education, request);
        EducationDetailDO saved = educationDetailDAO.save(education);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Education added successfully", EducationDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<EducationDTO>> updateEducation(String educationId, EducationRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        Long rawId = HashIdUtil.decodeOrParse(educationId);
        if (rawId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid education ID"));
        }
        EducationDetailDO education = educationDetailDAO.findByEducationId(rawId);
        if (education == null || !education.getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Education record not found"));
        }
        mapEducationDetails(education, request);
        EducationDetailDO saved = educationDetailDAO.save(education);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        return ResponseEntity.ok(ApiResponse.success(200, "Education updated successfully", EducationDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteEducation(String educationId) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        Long rawId = HashIdUtil.decodeOrParse(educationId);
        if (rawId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid education ID"));
        }
        EducationDetailDO education = educationDetailDAO.findByEducationId(rawId);
        if (education == null || !education.getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Education record not found"));
        }
        educationDetailDAO.delete(education);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        return ResponseEntity.ok(ApiResponse.success(200, "Education deleted successfully", null));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ExperienceDTO>> addExperience(ExperienceRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        ProfessionalDO prof = new ProfessionalDO();
        prof.setUserDO(userDO);
        mapExperienceDetails(prof, request);
        ProfessionalDO saved = professionalDAO.save(prof);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Experience added successfully", ExperienceDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ExperienceDTO>> updateExperience(String experienceId, ExperienceRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        Long rawId = HashIdUtil.decodeOrParse(experienceId);
        if (rawId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid experience ID"));
        }
        ProfessionalDO prof = professionalDAO.findByProfessionalId(rawId);
        if (prof == null || !prof.getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Experience record not found"));
        }
        mapExperienceDetails(prof, request);
        ProfessionalDO saved = professionalDAO.save(prof);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        return ResponseEntity.ok(ApiResponse.success(200, "Experience updated successfully", ExperienceDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteExperience(String experienceId) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        Long rawId = HashIdUtil.decodeOrParse(experienceId);
        if (rawId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid experience ID"));
        }
        ProfessionalDO prof = professionalDAO.findByProfessionalId(rawId);
        if (prof == null || !prof.getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Experience record not found"));
        }
        professionalDAO.delete(prof);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        return ResponseEntity.ok(ApiResponse.success(200, "Experience deleted successfully", null));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ProjectDTO>> addProject(String experienceId, ProjectRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        String expIdStr = StringUtils.isNotBlank(experienceId) ? experienceId : request.getExperienceId();
        if (StringUtils.isBlank(expIdStr)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Experience ID is required to link the project"));
        }
        Long expId = HashIdUtil.decodeOrParse(expIdStr);
        if (expId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid experience ID format"));
        }
        ProfessionalDO prof = professionalDAO.findByProfessionalId(expId);
        if (prof == null || prof.getUserDO() == null || !prof.getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Experience record not found or access denied"));
        }
        ProjectDO project = new ProjectDO();
        project.setProfessionalDO(prof);
        mapProjectDetails(project, request);
        ProjectDO saved = projectDAO.save(project);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Project created successfully", ProjectDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ProjectDTO>> updateProject(String projectId, ProjectRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        String idToUse = StringUtils.isNotBlank(projectId) ? projectId : request.getProjectId();
        if (StringUtils.isBlank(idToUse)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Project ID is required"));
        }
        Long pId = HashIdUtil.decodeOrParse(idToUse);
        if (pId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid project ID format"));
        }
        ProjectDO project = projectDAO.findByProjectId(pId);
        if (project == null || project.getProfessionalDO() == null ||
                project.getProfessionalDO().getUserDO() == null ||
                !project.getProfessionalDO().getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Project record not found or access denied"));
        }
        mapProjectDetails(project, request);
        ProjectDO saved = projectDAO.save(project);
        return ResponseEntity.ok(ApiResponse.success(200, "Project updated successfully", ProjectDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteProject(String projectId) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        if (StringUtils.isBlank(projectId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Project ID is required"));
        }
        Long pId = HashIdUtil.decodeOrParse(projectId);
        if (pId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid project ID format"));
        }
        ProjectDO project = projectDAO.findByProjectId(pId);
        if (project == null || project.getProfessionalDO() == null ||
                project.getProfessionalDO().getUserDO() == null ||
                !project.getProfessionalDO().getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Project record not found or access denied"));
        }
        projectDAO.delete(project);
        return ResponseEntity.ok(ApiResponse.messageOnly(200, "Project deleted successfully"));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<ProjectDTO>> getProjectById(String projectId) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        if (StringUtils.isBlank(projectId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Project ID is required"));
        }
        Long pId = HashIdUtil.decodeOrParse(projectId);
        if (pId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid project ID format"));
        }
        ProjectDO project = projectDAO.findByProjectId(pId);
        if (project == null || project.getProfessionalDO() == null ||
                project.getProfessionalDO().getUserDO() == null ||
                !project.getProfessionalDO().getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Project record not found or access denied"));
        }
        return ResponseEntity.ok(ApiResponse.success(200, "Project retrieved successfully", ProjectDTO.fromEntity(project)));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ProjectDTO>>> getUserProjects(String experienceId) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        List<ProjectDO> projectList;
        if (StringUtils.isNotBlank(experienceId)) {
            Long expId = HashIdUtil.decodeOrParse(experienceId);
            if (expId == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponse.error(400, "Invalid experience ID format"));
            }
            projectList = projectDAO.findByExperienceIdAndUserId(expId, userDO.getUserId());
        } else {
            projectList = projectDAO.findByUserId(userDO.getUserId());
        }
        List<ProjectDTO> dtoList = (projectList != null) ?
                projectList.stream().map(ProjectDTO::fromEntity).toList() : List.of();
        return ResponseEntity.ok(ApiResponse.success(200, "Projects retrieved successfully", dtoList));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AchievementDTO>> addAchievement(AchievementRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        AchievementDO achievement = new AchievementDO();
        achievement.setUserDO(userDO);
        achievement.setAchievement(request.getAchievement());
        AchievementDO saved = achievementDAO.save(achievement);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Achievement added successfully", AchievementDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<AchievementDTO>> updateAchievement(String achievementId, AchievementRequest request) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        Long achId = HashIdUtil.decodeOrParse(achievementId);
        if (achId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid achievement ID"));
        }
        AchievementDO achievement = achievementDAO.findById(achId).orElse(null);
        if (achievement == null || !achievement.getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Achievement record not found"));
        }
        achievement.setAchievement(request.getAchievement());
        AchievementDO saved = achievementDAO.save(achievement);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        return ResponseEntity.ok(ApiResponse.success(200, "Achievement updated successfully", AchievementDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteAchievement(String achievementId) {
        UserDO userDO = userAuthContext.getAuthenticatedUser();
        Long achId = HashIdUtil.decodeOrParse(achievementId);
        if (achId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Invalid achievement ID"));
        }
        AchievementDO achievement = achievementDAO.findById(achId).orElse(null);
        if (achievement == null || !achievement.getUserDO().getUserId().equals(userDO.getUserId())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Achievement record not found"));
        }
        achievementDAO.delete(achievement);
        if (userCacheService != null) userCacheService.evictUserCache(userDO.getUserId());
        return ResponseEntity.ok(ApiResponse.success(200, "Achievement deleted successfully", null));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<UserProfileDTO>> getUserProfileByUserId(String identifier) {
        Long targetUserId = HashIdUtil.decodeOrParse(identifier);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User profile not found or invalid profile ID"));
        }
        UserDO targetUser = userDAO.findByIdWithFullProfile(targetUserId).orElse(null);
        if (targetUser == null || targetUser.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User profile not found"));
        }
        UserDO currentUser = null;
        try {
            currentUser = userAuthContext.getAuthenticatedUser();
        } catch (Exception ignored) {
        }
        if (currentUser != null && userBlockDAO.areUsersMutuallyBlocked(currentUser, targetUser)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User profile not found"));
        }
        boolean isOwnProfile = (currentUser != null && currentUser.getUserId().equals(targetUser.getUserId()));
        String connectionStatus = "NOT_CONNECTED";
        if (isOwnProfile) {
            connectionStatus = "SELF";
        } else if (currentUser != null) {
            try {
                UserFriendListDO friendRecord = userFriendDAO.findRequestedUserDO(currentUser, targetUser);
                if (friendRecord != null) {
                    if (friendRecord.isAccepted()) {
                        connectionStatus = "CONNECTED";
                    } else if (friendRecord.getRequestedUser() != null &&
                            friendRecord.getRequestedUser().getUserId().equals(currentUser.getUserId())) {
                        connectionStatus = "REQUEST_SENT";
                    } else {
                        connectionStatus = "REQUEST_RECEIVED";
                    }
                }
            } catch (Exception ignored) {
            }
        }
        int connectionCount = 0;
        try {
            connectionCount = userFriendDAO.getFriendCount(targetUser);
        } catch (Exception ignored) {
        }
        ProfileConnectionsDTO connectionsDTO = ProfileConnectionsDTO.builder()
                .totalConnections(connectionCount)
                .status(connectionStatus)
                .pendingRequestsCount(isOwnProfile ? userFriendDAO.getRequestReceivedCount(targetUser) : null)
                .build();

        double overAllRating = targetUser.getOverAllRating();
        long totalReviewsCount = 0;
        List<RatingReviewDTO> topReviews = Collections.emptyList();
        boolean hasReviewed = false;
        boolean hasCompletedSession = false;
        Long currentUserIdVal = (currentUser != null) ? currentUser.getUserId() : null;
        try {
            totalReviewsCount = userRatingDAO.getGivenRatingCount(targetUser.getUserId());
            Page<UserRatingDO> remarkPage = userRatingDAO.getRemarkList(targetUser, PageRequest.of(0, 10));
            if (remarkPage != null && remarkPage.hasContent()) {
                topReviews = remarkPage.getContent().stream()
                        .map(entity -> RatingReviewDTO.fromEntity(entity, currentUserIdVal))
                        .toList();
            }
            if (currentUser != null && !isOwnProfile) {
                UserRatingDO existingReview = userRatingDAO.findByRemarkForUser(currentUser, targetUser);
                hasReviewed = (existingReview != null);
                hasCompletedSession = liveSessionDAO.existsByLearnerAndProviderAndStatus(currentUser, targetUser, SessionStatus.COMPLETED);
            }
        } catch (Exception ignored) {
        }
        boolean canReview = !isOwnProfile && currentUser != null && hasCompletedSession && !hasReviewed;

        ProfileRatingsDTO ratingsDTO = ProfileRatingsDTO.builder()
                .overAllRating(overAllRating)
                .totalReviewsCount(totalReviewsCount)
                .canReview(canReview)
                .hasReviewed(hasReviewed)
                .topReviews(topReviews)
                .build();

        int postedJobsCount = 0;
        try {
            postedJobsCount = jobDAO.findByEmailAddressCount(targetUser.getEmailAddress());
        } catch (Exception ignored) {
        }
        ProfileJobsDTO jobsDTO = ProfileJobsDTO.builder()
                .appliedJobsCount(isOwnProfile ? applyJobDAO.appliedJobCount(targetUser.getEmailAddress()) : 0)
                .postedJobsCount(postedJobsCount)
                .build();

        ReportDetailsDTO myReportDTO = null;
        List<ReportDetailsDTO> reportsReceivedList = null;
        if (isOwnProfile) {
            try {
                Page<ReportUserDO> reportedPage = reportUserDAO.getUserReportedList(targetUser, PageRequest.of(0, 10));
                if (reportedPage != null && reportedPage.hasContent()) {
                    reportsReceivedList = reportedPage.getContent().stream()
                            .map(r -> ReportDetailsDTO.fromEntity(r, true))
                            .toList();
                }
            } catch (Exception ignored) {
            }
        } else if (currentUser != null) {
            try {
                ReportUserDO activeReport = reportUserDAO.findActiveReport(currentUser, targetUser);
                if (activeReport != null) {
                    myReportDTO = ReportDetailsDTO.fromEntity(activeReport, false);
                } else {
                    List<ReportUserDO> pastReports = reportUserDAO.findReportsBetweenUsers(currentUser, targetUser);
                    if (pastReports != null && !pastReports.isEmpty()) {
                        myReportDTO = ReportDetailsDTO.fromEntity(pastReports.getFirst(), false);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        Integer completedSessionsCount = null;
        if (liveSessionDAO != null && (targetUser.isMentorVerified() || targetUser.isAvailableForSession())) {
            try {
                completedSessionsCount = (int) liveSessionDAO.countByProviderAndStatus(targetUser, SessionStatus.COMPLETED);
            } catch (Exception ignored) {
            }
        }

        UserBaseProfileDTO baseProfile = (userCacheService != null)
                ? userCacheService.getCachedUserBase(targetUser.getUserId())
                : null;
        UserProfileDTO profileDTO = stitchUserProfile(
                baseProfile,
                targetUser,
                connectionsDTO,
                ratingsDTO,
                jobsDTO,
                myReportDTO,
                reportsReceivedList,
                isOwnProfile,
                completedSessionsCount);
        return ResponseEntity.ok(ApiResponse.success(200, "User profile retrieved successfully", profileDTO));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ProfileSessionDTO>> toggleSessionAvailability() {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "User is not authenticated"));
        }
        UserDO user = userDAO.findById(currentUser.getUserId()).orElse(currentUser);
        if (user.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Your account is blocked"));
        }
        boolean targetStatus = !user.isAvailableForSession();
        if (targetStatus && !user.isMentorVerified()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only verified mentors can be open for live sessions. Please complete mentor verification first."));
        }
        user.setAvailableForSession(targetStatus);
        UserDO saved = userDAO.save(user);
        if (userCacheService != null) userCacheService.evictUserCache(user.getUserId());
        log.info("User {} session availability toggled to {}", user.getEmailAddress(), saved.isAvailableForSession());
        return ResponseEntity.ok(ApiResponse.success(200, "Session availability updated successfully", ProfileSessionDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ProfileSessionDTO>> updateSessionPricing(SessionPricingRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        if (request.getSessionRatePerMinute() != null) {
            currentUser.setSessionRatePerMinute(request.getSessionRatePerMinute());
        }
        if (request.getSessionDiscountPercentage() != null) {
            currentUser.setSessionDiscountPercentage(request.getSessionDiscountPercentage());
        }
        UserDO saved = userDAO.save(currentUser);
        if (userCacheService != null) userCacheService.evictUserCache(currentUser.getUserId());
        log.info("User {} updated session pricing: rate={}, discount={}%", currentUser.getEmailAddress(), saved.getSessionRatePerMinute(), saved.getSessionDiscountPercentage());
        return ResponseEntity.ok(ApiResponse.success(200, "Session pricing updated successfully", ProfileSessionDTO.fromEntity(saved)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<MentorVerificationResponseDTO>> requestMentorVerification(MentorVerificationRequestDTO request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "User is not authenticated"));
        }
        UserDO user = userDAO.findById(currentUser.getUserId()).orElse(currentUser);
        if (user.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Your account is blocked"));
        }
        if (user.isMentorVerified()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You are already a verified mentor"));
        }

        Optional<RequestedUserForLiveSessionApprovalDO> existingOpt =
                sessionApprovalDAO.findByRequestedUserDO_UserId(user.getUserId());

        if (existingOpt.isPresent() && "PENDING".equalsIgnoreCase(existingOpt.get().getStatus())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You have already submitted a pending mentor verification request"));
        }

        RequestedUserForLiveSessionApprovalDO approvalDO = existingOpt.orElseGet(() ->
                RequestedUserForLiveSessionApprovalDO.builder()
                        .requestedUserDO(user)
                        .build()
        );

        String remarks = (request != null && request.getRemarks() != null)
                ? request.getRemarks().trim()
                : null;

        approvalDO.setStatus("PENDING");
        approvalDO.setRequestedTime(CommonUtils.getCurrentLongTime());
        approvalDO.setReviewedTime(null);
        approvalDO.setReviewedByAdminEmail(null);
        approvalDO.setRemarks(remarks);

        RequestedUserForLiveSessionApprovalDO savedApproval = sessionApprovalDAO.save(approvalDO);
        log.info("User {} submitted mentor verification request (requestId={})", user.getEmailAddress(), savedApproval.getRequestedId());

        String encodedUserId = HashIdUtil.encode(user.getUserId());
        MentorVerificationResponseDTO responseDTO = MentorVerificationResponseDTO.builder()
                .requestId(HashIdUtil.encode(savedApproval.getRequestedId()))
                .userId(encodedUserId)
                .status(savedApproval.getStatus())
                .remarks(savedApproval.getRemarks())
                .requestedTime(savedApproval.getRequestedTime())
                .build();

        return ResponseEntity.ok(ApiResponse.success(200, "Mentor verification request submitted successfully", responseDTO));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<RatingReviewDTO>> submitUserRating(String targetUserIdentifier, RatingRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long targetUserId = HashIdUtil.decodeOrParse(targetUserIdentifier);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found or invalid user ID"));
        }
        if (currentUser.getUserId().equals(targetUserId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot rate or review your own profile"));
        }
        UserDO targetUser = userDAO.findById(targetUserId).orElse(null);
        if (targetUser == null || targetUser.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found"));
        }
        List<LiveSessionDO> unreviewedSessions = liveSessionDAO.findUnreviewedCompletedSessions(
                currentUser, targetUser, SessionStatus.COMPLETED);

        boolean hasAnyCompletedSession = !unreviewedSessions.isEmpty() ||
                liveSessionDAO.existsByLearnerAndProviderAndStatus(currentUser, targetUser, SessionStatus.COMPLETED);

        if (!hasAnyCompletedSession) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Only learners who have taken and completed a live mentorship session with this mentor can post a rating and review."));
        }

        UserRatingDO existingRating = userRatingDAO.findByRemarkForUser(currentUser, targetUser);
        if (existingRating != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "You have already reviewed this user. Reviews are permanent and cannot be modified."));
        }

        Long linkedSessionId = null;
        if (!unreviewedSessions.isEmpty()) {
            LiveSessionDO sessionToLink = unreviewedSessions.getFirst();
            sessionToLink.setRatingValue(request.getRatingValue());
            sessionToLink.setReviewComment(request.getUserRemark() != null ? request.getUserRemark().trim() : null);
            sessionToLink.setReviewedAt(CommonUtils.getCurrentLongTime());
            sessionToLink.setUpdatedAt(CommonUtils.getCurrentLongTime());
            liveSessionDAO.save(sessionToLink);
            linkedSessionId = sessionToLink.getSessionId();
        }

        UserRatingDO newRating = new UserRatingDO();
        newRating.setRatedByUserDO(currentUser);
        newRating.setRatedForUserDO(targetUser);
        newRating.setRatingValue(request.getRatingValue());
        newRating.setUserRemark(request.getUserRemark() != null ? request.getUserRemark().trim() : null);
        newRating.setCreatedTime(CommonUtils.getCurrentLongTime());
        newRating.setLiveSessionId(linkedSessionId);
        newRating.setVerifiedSession(true);
        UserRatingDO saved = userRatingDAO.save(newRating);

        try {
            double overall = userRatingDAO.getOverAllRatingValue(targetUserId);
            targetUser.setOverAllRating(Math.round(overall * 100.0) / 100.0);
            userDAO.save(targetUser);
        } catch (Exception ignored) {
        }
        log.info("User {} successfully rated User {} with {} stars", currentUser.getEmailAddress(), targetUser.getEmailAddress(), request.getRatingValue());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Review submitted successfully", RatingReviewDTO.fromEntity(saved, currentUser.getUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<RatingReviewDTO>>> getUserRatings(String userIdentifier, int pageNo, int pageSize) {
        Long targetUserId = HashIdUtil.decodeOrParse(userIdentifier);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found or invalid user ID"));
        }
        UserDO targetUser = userDAO.findById(targetUserId).orElse(null);
        if (targetUser == null || targetUser.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found"));
        }
        UserDO currentUser = null;
        try {
            currentUser = userAuthContext.getAuthenticatedUser();
        } catch (Exception ignored) {
        }
        if (currentUser != null && userBlockDAO.areUsersMutuallyBlocked(currentUser, targetUser)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User profile not found"));
        }
        Long currentUserIdVal = (currentUser != null) ? currentUser.getUserId() : null;
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<UserRatingDO> ratingPage = userRatingDAO.getRemarkList(targetUser, pageRequest);
        List<RatingReviewDTO> items = Collections.emptyList();
        if (ratingPage != null && ratingPage.hasContent()) {
            items = ratingPage.getContent().stream()
                    .map(r -> RatingReviewDTO.fromEntity(r, currentUserIdVal))
                    .toList();
        }
        double averageRating = targetUser.getOverAllRating();
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(ratingPage != null ? ratingPage.getTotalPages() : 0)
                .totalRecords(ratingPage != null ? ratingPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "User reviews retrieved successfully", items, pageMeta, Map.of("averageRating", averageRating)));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<RatingReviewDTO>>> getMyRatings(int pageNo, int pageSize) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        return getUserRatings(String.valueOf(currentUser.getUserId()), pageNo, pageSize);
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ReportDetailsDTO>> reportUser(String targetUserIdentifier, ReportRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long targetUserId = HashIdUtil.decodeOrParse(targetUserIdentifier);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found or invalid user ID"));
        }
        if (currentUser.getUserId().equals(targetUserId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot report your own account"));
        }
        UserDO targetUser = userDAO.findById(targetUserId).orElse(null);
        if (targetUser == null || targetUser.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found"));
        }
        ReportUserDO existingActive = reportUserDAO.findActiveReport(currentUser, targetUser);
        if (existingActive != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "You already have an active report submitted against this user."));
        }
        ReportUserDO reportDO = ReportUserDO.builder()
                .reportedByUserDO(currentUser)
                .reportedToUserDO(targetUser)
                .reportType(request.getType().trim().toUpperCase())
                .reportComment(request.getComment() != null ? request.getComment().trim() : null)
                .reportTime(CommonUtils.getCurrentLongTime())
                .status("ACTIVE")
                .build();
        ReportUserDO saved = reportUserDAO.save(reportDO);
        log.info("Report filed by {} against {} for {}", currentUser.getEmailAddress(), targetUser.getEmailAddress(), request.getType());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Report submitted successfully. Our team will review the issue.", ReportDetailsDTO.fromEntity(saved, false)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ReportDetailsDTO>> withdrawReport(String reportIdentifier, WithdrawReportRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long reportId = HashIdUtil.decodeOrParse(reportIdentifier);
        if (reportId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found or invalid report ID"));
        }
        ReportUserDO reportDO = reportUserDAO.findById(reportId).orElse(null);
        if (reportDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found"));
        }
        if (!reportDO.getReportedByUserDO().getUserId().equals(currentUser.getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You can only withdraw reports submitted by yourself"));
        }
        if (!"ACTIVE".equalsIgnoreCase(reportDO.getStatus())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Only active reports can be withdrawn"));
        }
        reportDO.setStatus("WITHDRAWN");
        reportDO.setWithdrawnTime(CommonUtils.getCurrentLongTime());
        reportDO.setWithdrawnBy("USER");
        reportDO.setWithdrawnByName(currentUser.getFullName());
        reportDO.setWithdrawnByDesignation(currentUser.getJobProfileName());
        if (request != null && request.getWithdrawnReason() != null) {
            reportDO.setWithdrawnReason(request.getWithdrawnReason().trim());
        } else {
            reportDO.setWithdrawnReason("Withdrawn by mutual agreement");
        }
        ReportUserDO saved = reportUserDAO.save(reportDO);
        log.info("Report {} withdrawn by user {}", reportId, currentUser.getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "Report withdrawn successfully", ReportDetailsDTO.fromEntity(saved, false)));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ReportDetailsDTO>>> getReceivedReports(int pageNo, int pageSize) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<ReportUserDO> reportsPage = reportUserDAO.getUserReportedList(currentUser, pageRequest);
        List<ReportDetailsDTO> items = Collections.emptyList();
        if (reportsPage != null && reportsPage.hasContent()) {
            items = reportsPage.getContent().stream()
                    .map(r -> ReportDetailsDTO.fromEntity(r, true))
                    .toList();
        }
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(reportsPage != null ? reportsPage.getTotalPages() : 0)
                .totalRecords(reportsPage != null ? reportsPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Received reports retrieved successfully", items, pageMeta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ReportDetailsDTO>>> getFiledReports(int pageNo, int pageSize) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<ReportUserDO> reportsPage = reportUserDAO.getReportsFiledByUser(currentUser, pageRequest);
        List<ReportDetailsDTO> items = Collections.emptyList();
        if (reportsPage != null && reportsPage.hasContent()) {
            items = reportsPage.getContent().stream()
                    .map(r -> ReportDetailsDTO.fromEntity(r, false))
                    .toList();
        }
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(reportsPage != null ? reportsPage.getTotalPages() : 0)
                .totalRecords(reportsPage != null ? reportsPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Filed reports retrieved successfully", items, pageMeta));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<DiscussionMessageDTO>> sendDiscussionMessage(String reportIdentifier, DiscussionMessageRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long reportId = HashIdUtil.decodeOrParse(reportIdentifier);
        if (reportId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found or invalid report ID"));
        }
        ReportUserDO reportDO = reportUserDAO.findById(reportId).orElse(null);
        if (reportDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found"));
        }
        boolean isReporter = reportDO.getReportedByUserDO().getUserId().equals(currentUser.getUserId());
        boolean isReported = reportDO.getReportedToUserDO().getUserId().equals(currentUser.getUserId());
        if (!isReporter && !isReported) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You are not authorized to participate in this discussion"));
        }
        ReportDiscussionDO discussionDO = ReportDiscussionDO.builder()
                .reportUserDO(reportDO)
                .senderUserDO(currentUser)
                .message(request.getMessage().trim())
                .sentTime(CommonUtils.getCurrentLongTime())
                .build();
        ReportDiscussionDO saved = reportDiscussionDAO.save(discussionDO);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Message sent in resolution thread", DiscussionMessageDTO.fromEntity(saved, currentUser.getUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<DiscussionMessageDTO>>> getDiscussionMessages(String reportIdentifier) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long reportId = HashIdUtil.decodeOrParse(reportIdentifier);
        if (reportId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found or invalid report ID"));
        }
        ReportUserDO reportDO = reportUserDAO.findById(reportId).orElse(null);
        if (reportDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found"));
        }
        boolean isReporter = reportDO.getReportedByUserDO().getUserId().equals(currentUser.getUserId());
        boolean isReported = reportDO.getReportedToUserDO().getUserId().equals(currentUser.getUserId());
        if (!isReporter && !isReported) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You are not authorized to view this discussion"));
        }
        List<ReportDiscussionDO> messages = reportDiscussionDAO.findByReportUserDOOrderBySentTimeAsc(reportDO);
        List<DiscussionMessageDTO> dtos = messages.stream()
                .map(m -> DiscussionMessageDTO.fromEntity(m, currentUser.getUserId()))
                .toList();
        return ResponseEntity.ok(ApiResponse.success(200, "Discussion messages retrieved successfully", dtos));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<DiscussionMessageDTO>>> getDiscussionMessages(String reportIdentifier, int pageNo, int pageSize) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long reportId = HashIdUtil.decodeOrParse(reportIdentifier);
        if (reportId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found or invalid report ID"));
        }
        ReportUserDO reportDO = reportUserDAO.findById(reportId).orElse(null);
        if (reportDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Report not found"));
        }
        boolean isReporter = reportDO.getReportedByUserDO().getUserId().equals(currentUser.getUserId());
        boolean isReported = reportDO.getReportedToUserDO().getUserId().equals(currentUser.getUserId());
        if (!isReporter && !isReported) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You are not authorized to view this discussion"));
        }
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<ReportDiscussionDO> messagesPage = reportDiscussionDAO.findByReportUserDO(reportDO, pageRequest);
        List<DiscussionMessageDTO> items = Collections.emptyList();
        if (messagesPage != null && messagesPage.hasContent()) {
            items = messagesPage.getContent().stream()
                    .map(m -> DiscussionMessageDTO.fromEntity(m, currentUser.getUserId()))
                    .toList();
        }
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(messagesPage != null ? messagesPage.getTotalPages() : 0)
                .totalRecords(messagesPage != null ? messagesPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Discussion messages retrieved successfully", items, pageMeta));
    }

    // ==========================================
    // Phase 2: Modern Connection APIs
    // ==========================================
    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ConnectionItemDTO>> sendConnectionRequest(String targetUserId, SendConnectionRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long tUserId = HashIdUtil.decodeOrParse(targetUserId);
        if (tUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found or invalid user ID"));
        }
        if (currentUser.getUserId().equals(tUserId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot connect with your own profile"));
        }
        UserDO targetUser = userDAO.findById(tUserId).orElse(null);
        if (targetUser == null || targetUser.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found"));
        }
        if (userBlockDAO.areUsersMutuallyBlocked(currentUser, targetUser)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Unable to send connection request to this user"));
        }
        UserFriendListDO existingRecord = userFriendDAO.findRequestedUserDO(currentUser, targetUser);
        if (existingRecord != null) {
            if (existingRecord.isAccepted() || existingRecord.getStatus() == ConnectionStatus.ACCEPTED) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(ApiResponse.error(409, "You are already connected with this user"));
            }
            if (existingRecord.getUserDO().getUserId().equals(currentUser.getUserId())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(ApiResponse.error(409, "You have already sent a pending connection request to this user"));
            }
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "A connection request from this user is already pending. Please accept or decline the existing invitation."));
        }
        String note = (request != null && request.getConnectionNote() != null) ? request.getConnectionNote().trim() : null;
        UserFriendListDO newRequest = UserFriendListDO.builder()
                .userDO(currentUser)
                .requestedUser(targetUser)
                .isAccepted(false)
                .status(ConnectionStatus.PENDING)
                .connectionNote(note)
                .createdAt(CommonUtils.getCurrentLongTime())
                .build();
        UserFriendListDO saved = userFriendDAO.save(newRequest);
        if (eventPublisher != null) {
            String msg = currentUser.getFullName() + " sent you a connection request" + (note != null ? ": \"" + note + "\"" : "");
            eventPublisher.publish(currentUser, targetUser, NotificationType.CONNECTION_REQUEST, saved.getFriendListId(), msg);
        } else {
            try {
                threadExecutor.connectionRequestMailNotification(currentUser, targetUser, saved);
            } catch (Exception ignored) {
            }
        }
        log.info("Connection request sent by {} to {}", currentUser.getEmailAddress(), targetUser.getEmailAddress());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(201, "Connection request sent successfully", ConnectionItemDTO.fromEntity(saved, targetUser)));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ConnectionItemDTO>> acceptConnectionRequest(String requestId) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long rId = HashIdUtil.decodeOrParse(requestId);
        if (rId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Connection request not found or invalid request ID"));
        }
        UserFriendListDO friendDO = userFriendDAO.getUserFriend(rId);
        if (friendDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Connection request not found"));
        }
        if (!friendDO.getRequestedUser().getUserId().equals(currentUser.getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You are not authorized to accept this connection request"));
        }
        if (friendDO.isAccepted()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "Connection request is already accepted"));
        }
        friendDO.setAccepted(true);
        friendDO.setStatus(ConnectionStatus.ACCEPTED);
        friendDO.setConnectedAt(CommonUtils.getCurrentLongTime());
        UserFriendListDO saved = userFriendDAO.save(friendDO);
        if (eventPublisher != null) {
            eventPublisher.publish(currentUser, friendDO.getUserDO(), NotificationType.CONNECTION_ACCEPTED, saved.getFriendListId(),
                    currentUser.getFullName() + " accepted your connection request");
        } else {
            try {
                threadExecutor.connectionRequestApprovalMailNotification(currentUser, friendDO.getUserDO(), saved);
            } catch (Exception ignored) {
            }
        }
        log.info("User {} accepted connection request from {}", currentUser.getEmailAddress(), friendDO.getUserDO().getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "Connection request accepted successfully", ConnectionItemDTO.fromEntity(saved, friendDO.getUserDO())));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> rejectConnectionRequest(String requestId) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long rId = HashIdUtil.decodeOrParse(requestId);
        if (rId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Connection request not found or invalid request ID"));
        }
        UserFriendListDO friendDO = userFriendDAO.getUserFriend(rId);
        if (friendDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Connection request not found"));
        }
        if (!friendDO.getRequestedUser().getUserId().equals(currentUser.getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You are not authorized to reject this connection request"));
        }
        userFriendDAO.delete(friendDO);
        try {
            notificationDAO.deleteByNotificationTypeId(friendDO.getFriendListId());
        } catch (Exception ignored) {
        }
        log.info("User {} rejected connection request from {}", currentUser.getEmailAddress(), friendDO.getUserDO().getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "Connection request declined successfully", null));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> withdrawConnectionRequest(String requestId) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long rId = HashIdUtil.decodeOrParse(requestId);
        if (rId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Connection request not found or invalid request ID"));
        }
        UserFriendListDO friendDO = userFriendDAO.getUserFriend(rId);
        if (friendDO == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Connection request not found"));
        }
        if (!friendDO.getUserDO().getUserId().equals(currentUser.getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You can only withdraw connection requests sent by yourself"));
        }
        if (friendDO.isAccepted()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "This request has already been accepted. Use remove connection instead."));
        }
        userFriendDAO.delete(friendDO);
        try {
            notificationDAO.deleteByNotificationTypeId(friendDO.getFriendListId());
        } catch (Exception ignored) {
        }
        log.info("User {} withdrew connection request to {}", currentUser.getEmailAddress(), friendDO.getRequestedUser().getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "Connection request withdrawn successfully", null));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> removeConnection(String connectionUserId) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long targetUserId = HashIdUtil.decodeOrParse(connectionUserId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found or invalid user ID"));
        }
        UserDO targetUser = userDAO.findById(targetUserId).orElse(null);
        if (targetUser == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found"));
        }
        UserFriendListDO friendDO = userFriendDAO.findRequestedUserDO(currentUser, targetUser);
        if (friendDO == null || !friendDO.isAccepted()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "You are not currently connected with this user"));
        }
        userFriendDAO.delete(friendDO);
        log.info("Connection removed between {} and {}", currentUser.getEmailAddress(), targetUser.getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "Connection removed successfully", null));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> getMyActiveConnections(int pageNo, int pageSize, String query) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<UserFriendListDO> friendsPage;
        if (StringUtils.isNotBlank(query)) {
            friendsPage = userFriendDAO.searchActiveConnections(currentUser, query.trim(), pageRequest);
        } else {
            friendsPage = userFriendDAO.getFriendList(currentUser, pageRequest);
        }
        List<ConnectionItemDTO> items = Collections.emptyList();
        if (friendsPage != null && friendsPage.hasContent()) {
            items = friendsPage.getContent().stream()
                    .map(f -> {
                        UserDO other = f.getUserDO().getUserId().equals(currentUser.getUserId())
                                ? f.getRequestedUser()
                                : f.getUserDO();
                        return ConnectionItemDTO.fromEntity(f, other);
                    })
                    .toList();
        }
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(friendsPage != null ? friendsPage.getTotalPages() : 0)
                .totalRecords(friendsPage != null ? friendsPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Active connections retrieved successfully", items, pageMeta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> getReceivedConnectionRequests(int pageNo, int pageSize) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<UserFriendListDO> receivedPage = userFriendDAO.getRequestReceivedList(currentUser, pageRequest);
        List<ConnectionItemDTO> items = Collections.emptyList();
        if (receivedPage != null && receivedPage.hasContent()) {
            items = receivedPage.getContent().stream()
                    .map(f -> ConnectionItemDTO.fromEntity(f, f.getUserDO()))
                    .toList();
        }
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(receivedPage != null ? receivedPage.getTotalPages() : 0)
                .totalRecords(receivedPage != null ? receivedPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Received connection requests retrieved successfully", items, pageMeta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> getSentConnectionRequests(int pageNo, int pageSize) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<UserFriendListDO> sentPage = userFriendDAO.getRequestSendList(currentUser, pageRequest);
        List<ConnectionItemDTO> items = Collections.emptyList();
        if (sentPage != null && sentPage.hasContent()) {
            items = sentPage.getContent().stream()
                    .map(f -> ConnectionItemDTO.fromEntity(f, f.getRequestedUser()))
                    .toList();
        }
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(sentPage != null ? sentPage.getTotalPages() : 0)
                .totalRecords(sentPage != null ? sentPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Sent connection requests retrieved successfully", items, pageMeta));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<SuggestedConnectionDTO>>> getSuggestedConnections(int pageNo, int pageSize, String query) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);

        Set<Long> excludedIds = new HashSet<>();
        excludedIds.add(currentUser.getUserId());
        try {
            List<Long> connectedIds = userFriendDAO.findAllConnectedAndPendingUserIds(currentUser.getUserId());
            if (connectedIds != null) excludedIds.addAll(connectedIds);
        } catch (Exception ignored) {
        }
        try {
            List<Long> blockedIds = userBlockDAO.findAllBlockedAndBlockerUserIds(currentUser.getUserId());
            if (blockedIds != null) excludedIds.addAll(blockedIds);
        } catch (Exception ignored) {
        }
        try {
            List<Long> dismissedIds = userSuggestionDismissedDAO.findDismissedUserIdsByUserId(currentUser.getUserId());
            if (dismissedIds != null) excludedIds.addAll(dismissedIds);
        } catch (Exception ignored) {
        }

        String myJobProfile = StringUtils.isNotBlank(currentUser.getJobProfileName())
                ? currentUser.getJobProfileName().trim() : null;
        String myCity = StringUtils.isNotBlank(currentUser.getCity())
                ? currentUser.getCity().trim().toLowerCase() : null;
        Set<String> myClusterCities = getClusterCities(currentUser.getCity());

        Map<Long, UserDO> candidateMap = new LinkedHashMap<>();
        if (StringUtils.isNotBlank(query)) {
            List<UserDO> searchResults = userDAO.searchTopCandidates(query.trim(), PageRequest.of(0, 60));
            if (searchResults != null) {
                for (UserDO u : searchResults) {
                    if (!excludedIds.contains(u.getUserId())) {
                        candidateMap.putIfAbsent(u.getUserId(), u);
                    }
                }
            }
        } else {
            if (myJobProfile != null) {
                List<UserDO> profileCandidates = userDAO.findTopCandidatesByJobProfile(myJobProfile, PageRequest.of(0, 30));
                if (profileCandidates != null) {
                    for (UserDO u : profileCandidates) {
                        if (!excludedIds.contains(u.getUserId())) candidateMap.putIfAbsent(u.getUserId(), u);
                    }
                }
            }
            if (myCity != null) {
                List<UserDO> cityCandidates = userDAO.findTopCandidatesByCity(myCity, PageRequest.of(0, 20));
                if (cityCandidates != null) {
                    for (UserDO u : cityCandidates) {
                        if (!excludedIds.contains(u.getUserId())) candidateMap.putIfAbsent(u.getUserId(), u);
                    }
                }
            }
            List<UserDO> sessionCandidates = userDAO.findTopCandidatesOpenForLiveSession(PageRequest.of(0, 20));
            if (sessionCandidates != null) {
                for (UserDO u : sessionCandidates) {
                    if (!excludedIds.contains(u.getUserId())) candidateMap.putIfAbsent(u.getUserId(), u);
                }
            }
            List<UserDO> fallbackCandidates = userDAO.findTopCandidatesFallback(PageRequest.of(0, 40));
            if (fallbackCandidates != null) {
                for (UserDO u : fallbackCandidates) {
                    if (!excludedIds.contains(u.getUserId())) candidateMap.putIfAbsent(u.getUserId(), u);
                }
            }
        }

        record CandidateScored(UserDO user, double score) {}
        List<CandidateScored> scoredList = new ArrayList<>();
        for (UserDO c : candidateMap.values()) {
            double score = 0.0;
            if (myJobProfile != null && c.getJobProfileName() != null && myJobProfile.equalsIgnoreCase(c.getJobProfileName().trim())) {
                score += 100.0;
            }
            if (c.getCity() != null) {
                String cCityLower = c.getCity().trim().toLowerCase();
                if (cCityLower.equalsIgnoreCase(myCity)) {
                    score += 40.0;
                } else if (myClusterCities.contains(cCityLower)) {
                    score += 30.0;
                }
            }
            if (c.isAvailableForSession()) {
                score += 20.0;
            }
            if (c.getOverAllRating() > 0) {
                score += (c.getOverAllRating() * 10.0);
            }
            score += ThreadLocalRandom.current().nextDouble(0.0, 15.0);
            scoredList.add(new CandidateScored(c, score));
        }

        scoredList.sort((a, b) -> Double.compare(b.score(), a.score()));
        List<UserDO> rankedCandidates = scoredList.stream().map(CandidateScored::user).toList();

        int totalRecords = rankedCandidates.size();
        int totalPages = (int) Math.ceil((double) totalRecords / limit);
        int fromIndex = Math.min(pageIndex * limit, totalRecords);
        int toIndex = Math.min(fromIndex + limit, totalRecords);
        List<UserDO> pagedCandidates = rankedCandidates.subList(fromIndex, toIndex);

        List<SuggestedConnectionDTO> items = Collections.emptyList();
        if (!pagedCandidates.isEmpty()) {
            List<Long> candidateIds = pagedCandidates.stream().map(UserDO::getUserId).toList();
            List<Long> myFriendIds = userFriendDAO.findAcceptedFriendUserIds(currentUser.getUserId());
            Map<Long, Integer> mutualCountsMap = new HashMap<>();
            if (myFriendIds != null && !myFriendIds.isEmpty() && !candidateIds.isEmpty()) {
                try {
                    List<Object[]> mutualRows = userFriendDAO.countMutualConnectionsBatch(candidateIds, myFriendIds);
                    if (mutualRows != null) {
                        for (Object[] row : mutualRows) {
                            if (row.length >= 2 && row[0] != null && row[1] != null) {
                                mutualCountsMap.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }

            Map<Long, Integer> candidateSessionCountMap = new HashMap<>();
            if (liveSessionDAO != null && !candidateIds.isEmpty()) {
                try {
                    List<Object[]> sessionRows = liveSessionDAO.countCompletedSessionsByProviderUserIds(candidateIds);
                    if (sessionRows != null) {
                        for (Object[] row : sessionRows) {
                            if (row.length >= 2 && row[0] != null && row[1] != null) {
                                candidateSessionCountMap.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }

            Set<String> mySkills = new HashSet<>();
            try {
                List<Object[]> mySkillRows = skillDAO.findSkillsByUserIds(List.of(currentUser.getUserId()));
                if (mySkillRows != null) {
                    for (Object[] r : mySkillRows) {
                        if (r.length >= 2 && r[1] != null) mySkills.add(r[1].toString().trim().toLowerCase());
                    }
                }
            } catch (Exception ignored) {
            }

            Set<String> myCompanies = new HashSet<>();
            try {
                List<Object[]> myCompRows = professionalDAO.findCompaniesByUserIds(List.of(currentUser.getUserId()));
                if (myCompRows != null) {
                    for (Object[] r : myCompRows) {
                        if (r.length >= 2 && r[1] != null) myCompanies.add(r[1].toString().trim().toLowerCase());
                    }
                }
            } catch (Exception ignored) {
            }

            Map<Long, List<String>> candidateSkillsMap = new HashMap<>();
            try {
                List<Object[]> candSkillRows = skillDAO.findSkillsByUserIds(candidateIds);
                if (candSkillRows != null) {
                    for (Object[] r : candSkillRows) {
                        if (r.length >= 2 && r[0] != null && r[1] != null) {
                            candidateSkillsMap.computeIfAbsent(((Number) r[0]).longValue(), k -> new ArrayList<>())
                                    .add(r[1].toString().trim());
                        }
                    }
                }
            } catch (Exception ignored) {
            }

            Map<Long, List<String>> candidateCompaniesMap = new HashMap<>();
            try {
                List<Object[]> candCompRows = professionalDAO.findCompaniesByUserIds(candidateIds);
                if (candCompRows != null) {
                    for (Object[] r : candCompRows) {
                        if (r.length >= 2 && r[0] != null && r[1] != null) {
                            candidateCompaniesMap.computeIfAbsent(((Number) r[0]).longValue(), k -> new ArrayList<>())
                                    .add(r[1].toString().trim());
                        }
                    }
                }
            } catch (Exception ignored) {
            }

            Map<Long, List<String>> candidateCollegesMap = new HashMap<>();
            try {
                List<Object[]> candEduRows = educationDetailDAO.findSchoolsByUserIds(candidateIds);
                if (candEduRows != null) {
                    for (Object[] r : candEduRows) {
                        if (r.length >= 2 && r[0] != null && r[1] != null) {
                            candidateCollegesMap.computeIfAbsent(((Number) r[0]).longValue(), k -> new ArrayList<>())
                                    .add(r[1].toString().trim());
                        }
                    }
                }
            } catch (Exception ignored) {
            }

            items = pagedCandidates.stream().map(candidate -> {
                int mutualCount = mutualCountsMap.getOrDefault(candidate.getUserId(), 0);
                List<String> badges = new ArrayList<>();

                if (mutualCount > 0) {
                    badges.add(mutualCount + (mutualCount == 1 ? " mutual connection" : " mutual connections"));
                }

                String matchingCompany = null;
                List<String> candCompanies = candidateCompaniesMap.getOrDefault(candidate.getUserId(), Collections.emptyList());
                if (!myCompanies.isEmpty()) {
                    for (String comp : candCompanies) {
                        if (myCompanies.contains(comp.toLowerCase())) {
                            matchingCompany = comp;
                            break;
                        }
                    }
                }
                if (matchingCompany != null) {
                    badges.add("Both worked at " + matchingCompany);
                }

                String matchingCollege = null;
                List<String> candColleges = candidateCollegesMap.getOrDefault(candidate.getUserId(), Collections.emptyList());
                Set<String> myColleges = new HashSet<>();
                try {
                    List<Object[]> myEdu = educationDetailDAO.findSchoolsByUserIds(List.of(currentUser.getUserId()));
                    if (myEdu != null) {
                        for (Object[] r : myEdu) {
                            if (r.length >= 2 && r[1] != null) myColleges.add(r[1].toString().trim().toLowerCase());
                        }
                    }
                } catch (Exception ignored) {
                }
                if (!myColleges.isEmpty()) {
                    for (String col : candColleges) {
                        if (myColleges.contains(col.toLowerCase())) {
                            matchingCollege = col;
                            break;
                        }
                    }
                }
                if (matchingCollege != null) {
                    badges.add("Studied at " + matchingCollege);
                }

                if (candidate.getJobProfileName() != null && !candidate.getJobProfileName().isBlank()) {
                    badges.add(candidate.getJobProfileName().trim());
                }

                List<String> candSkills = candidateSkillsMap.getOrDefault(candidate.getUserId(), Collections.emptyList());
                List<String> sharedSkills = new ArrayList<>();
                if (!mySkills.isEmpty()) {
                    for (String sk : candSkills) {
                        if (mySkills.contains(sk.toLowerCase())) {
                            sharedSkills.add(sk);
                        }
                    }
                }
                if (!sharedSkills.isEmpty()) {
                    badges.add("Shared skills: " + String.join(", ", sharedSkills.stream().limit(3).toList()));
                }

                if (candidate.getCity() != null && !candidate.getCity().isBlank()) {
                    String cCityLower = candidate.getCity().trim().toLowerCase();
                    if (currentUser.getCity() != null && cCityLower.equalsIgnoreCase(currentUser.getCity().trim())) {
                        badges.add("Based in " + candidate.getCity().trim());
                    } else if (myClusterCities.contains(cCityLower)) {
                        String clusterName = getClusterDisplayName(candidate.getCity());
                        badges.add(clusterName != null ? "In " + clusterName + " (" + candidate.getCity().trim() + ")" : "Near " + candidate.getCity().trim());
                    }
                }

                if (candidate.isAvailableForSession()) {
                    badges.add("Open for Session");
                }

                if (badges.isEmpty()) {
                    badges.add("Recommended for you");
                }

                String primaryReason = badges.getFirst();
                SuggestedConnectionDTO dto = SuggestedConnectionDTO.fromEntity(candidate, mutualCount, primaryReason, badges);
                int compSessions = candidateSessionCountMap.getOrDefault(candidate.getUserId(), 0);
                boolean isMentor = candidate.isMentorVerified() || candidate.isAvailableForSession() || compSessions > 0;
                dto.setRating(isMentor ? candidate.getOverAllRating() : null);
                dto.setTotalCompletedSessions(isMentor ? compSessions : null);
                return dto;
            }).toList();
        }

        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(totalPages)
                .totalRecords(totalRecords)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Suggested connections retrieved successfully", items, pageMeta));
    }

    private Set<String> getClusterCities(String city) {
        if (StringUtils.isBlank(city)) return Collections.emptySet();
        String normalized = city.trim().toLowerCase();
        for (Set<String> cluster : METRO_CLUSTERS.values()) {
            if (cluster.contains(normalized)) {
                return cluster;
            }
        }
        return Set.of(normalized);
    }

    private String getClusterDisplayName(String city) {
        if (StringUtils.isBlank(city)) return null;
        String normalized = city.trim().toLowerCase();
        for (Map.Entry<String, Set<String>> entry : METRO_CLUSTERS.entrySet()) {
            if (entry.getValue().contains(normalized)) {
                return switch (entry.getKey()) {
                    case "delhi-ncr" -> "Delhi NCR";
                    case "mumbai-mmr" -> "Mumbai MMR";
                    case "bengaluru" -> "Bengaluru";
                    case "hyderabad" -> "Hyderabad";
                    case "pune" -> "Pune Region";
                    case "kolkata" -> "Kolkata Region";
                    case "chennai" -> "Chennai Region";
                    default -> null;
                };
            }
        }
        return null;
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> dismissSuggestedConnection(String targetUserId) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long tUserId = HashIdUtil.decodeOrParse(targetUserId);
        if (tUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "Target user not found or invalid user ID"));
        }
        if (currentUser.getUserId().equals(tUserId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot dismiss yourself from suggestions"));
        }
        if (!userSuggestionDismissedDAO.existsByUserIdAndDismissedUserId(currentUser.getUserId(), tUserId)) {
            UserSuggestionDismissedDO dismissedDO = UserSuggestionDismissedDO.builder()
                    .userId(currentUser.getUserId())
                    .dismissedUserId(tUserId)
                    .dismissedAt(CommonUtils.getCurrentLongTime())
                    .build();
            userSuggestionDismissedDAO.save(dismissedDO);
            log.info("User {} dismissed suggested user {}", currentUser.getEmailAddress(), tUserId);
        }
        return ResponseEntity.ok(ApiResponse.success(200, "Suggestion dismissed successfully", null));
    }

    // ==========================================
    // Full-Fledged User Search & Advanced Filter API
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> searchUsers(int pageNo, int pageSize, String sortBy, String sortOrder, UserSearchFilterRequest filterRequest) {
        log.info("searchUsers requested with pageNo: {}, pageSize: {}, sortBy: {}, sortOrder: {}, filter: {}", pageNo, pageSize, sortBy, sortOrder, filterRequest);

        UserDO currentUser = null;
        try {
            currentUser = userAuthContext.getAuthenticatedUser();
        } catch (Exception ignored) {
        }
        Long currentUserId = currentUser != null ? currentUser.getUserId() : null;

        List<Long> blockedUserIds = Collections.emptyList();
        if (currentUserId != null) {
            try {
                blockedUserIds = userBlockDAO.findAllBlockedAndBlockerUserIds(currentUserId);
            } catch (Exception e) {
                log.warn("Error retrieving blocked users for user {}: {}", currentUserId, e.getMessage());
            }
        }

        Specification<UserDO> spec = com.jobSifarish.specification.UserSearchSpecification.buildSearchSpec(
                currentUserId, blockedUserIds, filterRequest);

        String column = StringUtils.isNotBlank(sortBy) ? sortBy.trim() : "overAllRating";
        String directionStr = StringUtils.isNotBlank(sortOrder) ? sortOrder.trim() : "desc";

        if ("RATING_DESC".equalsIgnoreCase(column)) {
            column = "overAllRating";
            directionStr = "desc";
        } else if ("RATING_ASC".equalsIgnoreCase(column)) {
            column = "overAllRating";
            directionStr = "asc";
        } else if ("SESSION_RATE_ASC".equalsIgnoreCase(column)) {
            column = "sessionRatePerMinute";
            directionStr = "asc";
        } else if ("SESSION_RATE_DESC".equalsIgnoreCase(column)) {
            column = "sessionRatePerMinute";
            directionStr = "desc";
        } else if ("NAME_ASC".equalsIgnoreCase(column)) {
            column = "fullName";
            directionStr = "asc";
        } else if ("NAME_DESC".equalsIgnoreCase(column)) {
            column = "fullName";
            directionStr = "desc";
        } else if ("LATEST".equalsIgnoreCase(column) || "id".equalsIgnoreCase(column)) {
            column = "userId";
            directionStr = "desc";
        } else if ("rating".equalsIgnoreCase(column)) {
            column = "overAllRating";
        } else if ("name".equalsIgnoreCase(column)) {
            column = "fullName";
        } else if ("sessionRate".equalsIgnoreCase(column)) {
            column = "sessionRatePerMinute";
        }

        Set<String> allowedColumns = Set.of(
                "overAllRating", "fullName", "sessionRatePerMinute", "userId",
                "city", "state", "emailAddress", "jobProfileName"
        );
        if (!allowedColumns.contains(column)) {
            log.warn("Requested sort column '{}' not available in UserDO model, defaulting to 'overAllRating'", column);
            column = "overAllRating";
        }

        Sort.Direction direction = "asc".equalsIgnoreCase(directionStr) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, column);
        if (!"userId".equals(column)) {
            sort = sort.and(Sort.by(Sort.Direction.DESC, "userId"));
        }

        int targetPage = Math.max(0, pageNo > 0 ? pageNo - 1 : 0);
        int targetSize = pageSize > 0 ? pageSize : 10;
        Pageable pageable = PageRequest.of(targetPage, targetSize, sort);

        Page<UserDO> userPage = userDAO.findAll(spec, pageable);
        if (userPage == null || !userPage.hasContent()) {
            return ResponseEntity.ok(ApiResponse.success(200, "User search results fetched successfully", Collections.emptyList()));
        }

        List<UserDO> users = userPage.getContent();
        List<Long> userIds = users.stream().map(UserDO::getUserId).toList();

        Map<Long, List<String>> skillsMap = new HashMap<>();
        try {
            List<Object[]> skillRows = skillDAO.findSkillsByUserIds(userIds);
            if (skillRows != null) {
                for (Object[] r : skillRows) {
                    if (r.length >= 2 && r[0] != null && r[1] != null) {
                        skillsMap.computeIfAbsent(((Number) r[0]).longValue(), k -> new ArrayList<>())
                                .add(r[1].toString().trim());
                    }
                }
            }
        } catch (Exception ignored) {
        }

        Map<Long, String> companyMap = new HashMap<>();
        Map<Long, String> designationMap = new HashMap<>();
        try {
            List<Object[]> profRows = professionalDAO.findExperiencesByUserIds(userIds);
            if (profRows != null) {
                for (Object[] r : profRows) {
                    if (r.length >= 3 && r[0] != null) {
                        Long uid = ((Number) r[0]).longValue();
                        if (!companyMap.containsKey(uid) && r[1] != null) {
                            companyMap.put(uid, r[1].toString().trim());
                        }
                        if (!designationMap.containsKey(uid) && r[2] != null) {
                            designationMap.put(uid, r[2].toString().trim());
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        Map<Long, String> eduMap = new HashMap<>();
        try {
            List<Object[]> eduRows = educationDetailDAO.findSchoolsByUserIds(userIds);
            if (eduRows != null) {
                for (Object[] r : eduRows) {
                    if (r.length >= 2 && r[0] != null && r[1] != null) {
                        Long uid = ((Number) r[0]).longValue();
                        if (!eduMap.containsKey(uid)) {
                            eduMap.put(uid, r[1].toString().trim());
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        Map<Long, Integer> completedSessionCountMap = new HashMap<>();
        if (liveSessionDAO != null && !userIds.isEmpty()) {
            try {
                List<Object[]> sessionRows = liveSessionDAO.countCompletedSessionsByProviderUserIds(userIds);
                if (sessionRows != null) {
                    for (Object[] row : sessionRows) {
                        if (row.length >= 2 && row[0] != null && row[1] != null) {
                            completedSessionCountMap.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        Map<Long, UserFriendListDO> friendshipMap = new HashMap<>();
        if (currentUser != null && !userIds.isEmpty()) {
            try {
                List<UserFriendListDO> friendships = userFriendDAO.findFriendshipsWithUsers(currentUser, userIds);
                if (friendships != null) {
                    for (UserFriendListDO friendDO : friendships) {
                        Long otherId = friendDO.getUserDO().getUserId().equals(currentUserId)
                                ? (friendDO.getRequestedUser() != null ? friendDO.getRequestedUser().getUserId() : null)
                                : (friendDO.getUserDO() != null ? friendDO.getUserDO().getUserId() : null);
                        if (otherId != null) {
                            friendshipMap.put(otherId, friendDO);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        List<ConnectionItemDTO> dtoList = new ArrayList<>();
        for (UserDO user : users) {
            Long uId = user.getUserId();
            UserFriendListDO friendDO = friendshipMap.get(uId);

            ConnectionStatus status = null;
            String relationship = "NOT_CONNECTED";
            String connectionId = null;
            String note = null;
            Long createdAt = null;
            Long connectedAt = null;

            if (friendDO != null) {
                connectionId = HashIdUtil.encode(friendDO.getFriendListId());
                note = friendDO.getConnectionNote();
                createdAt = friendDO.getCreatedAt();
                connectedAt = friendDO.getConnectedAt();
                status = friendDO.getStatus();
                if (friendDO.isAccepted()) {
                    relationship = "CONNECTED";
                } else if (friendDO.getUserDO() != null && friendDO.getUserDO().getUserId().equals(currentUserId)) {
                    relationship = "REQUEST_SENT";
                } else {
                    relationship = "REQUEST_RECEIVED";
                }
            }

            String profileImg = getS3UrlSafe(user.getProfileImageUrl());
            if (profileImg == null) {
                profileImg = user.getProfileImageUrl();
            }

            String convId = (currentUserId != null && uId != null) ? "conv_" + Math.min(currentUserId, uId) + "_" + Math.max(currentUserId, uId) : null;
            ConnectionItemDTO item = ConnectionItemDTO.builder()
                    .connectionId(connectionId)
                    .userId(HashIdUtil.encode(uId))
                    .conversationId(convId)
                    .fullName(user.getFullName())
                    .emailAddress(user.getEmailAddress())
                    .jobProfileName(user.getJobProfileName())
                    .city(user.getCity())
                    .state(user.getState())
                    .country(user.getCountry())
                    .profileImageUrl(profileImg)
                    .connectionNote(note)
                    .status(status)
                    .relationship(relationship)
                    .createdAt(createdAt)
                    .connectedAt(connectedAt)
                    .overAllRating(user.getOverAllRating())
                    .rating(user.isMentorVerified() || user.isAvailableForSession() || completedSessionCountMap.getOrDefault(uId, 0) > 0 ? user.getOverAllRating() : null)
                    .totalCompletedSessions(user.isMentorVerified() || user.isAvailableForSession() || completedSessionCountMap.getOrDefault(uId, 0) > 0 ? completedSessionCountMap.getOrDefault(uId, 0) : null)
                    .availableForSession(user.isAvailableForSession())
                    .mentorVerified(user.isMentorVerified())
                    .sessionRatePerMinute(user.getSessionRatePerMinute())
                    .sessionDiscountPercentage(user.getSessionDiscountPercentage())
                    .currentCompany(companyMap.get(uId))
                    .designation(designationMap.get(uId))
                    .educationInstitute(eduMap.get(uId))
                    .skills(skillsMap.getOrDefault(uId, Collections.emptyList()))
                    .mutualConnectionsCount(0)
                    .build();

            dtoList.add(item);
        }

        return ResponseEntity.ok(ApiResponse.success(200, "User search results fetched successfully", dtoList));
    }

    // ==========================================
    // User Blocking & Privacy APIs
    // ==========================================
    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> blockUser(String userId, BlockUserRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long targetUserId = HashIdUtil.decodeOrParse(userId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found or invalid user ID"));
        }
        if (currentUser.getUserId().equals(targetUserId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot block yourself"));
        }
        UserDO targetUser = userDAO.findById(targetUserId).orElse(null);
        if (targetUser == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found"));
        }
        if (userBlockDAO.existsByBlockerAndBlockedUser(currentUser, targetUser)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "This user is already blocked"));
        }
        UserFriendListDO friendRecord = userFriendDAO.findRequestedUserDO(currentUser, targetUser);
        if (friendRecord != null) {
            userFriendDAO.delete(friendRecord);
            try {
            notificationDAO.deleteByNotificationTypeId(friendRecord.getFriendListId());
        } catch (Exception ignored) {
        }
        }
        String reason = (request != null && request.getReason() != null) ? request.getReason().trim() : null;
        UserBlockDO blockDO = UserBlockDO.builder()
                .blocker(currentUser)
                .blockedUser(targetUser)
                .reason(reason)
                .createdAt(CommonUtils.getCurrentLongTime())
                .build();
        userBlockDAO.save(blockDO);
        log.info("User {} blocked User {}", currentUser.getEmailAddress(), targetUser.getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "User has been blocked successfully", null));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<Void>> unblockUser(String userId) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long targetUserId = HashIdUtil.decodeOrParse(userId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found or invalid user ID"));
        }
        UserDO targetUser = userDAO.findById(targetUserId).orElse(null);
        if (targetUser == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found"));
        }
        Optional<UserBlockDO> blockOpt = userBlockDAO.findByBlockerAndBlockedUser(currentUser, targetUser);
        if (blockOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User is not currently blocked by you"));
        }
        userBlockDAO.delete(blockOpt.get());
        log.info("User {} unblocked User {}", currentUser.getEmailAddress(), targetUser.getEmailAddress());
        return ResponseEntity.ok(ApiResponse.success(200, "User has been unblocked successfully", null));
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponse<ConnectionItemDTO>> unblockAndSendConnectionRequest(String userId, SendConnectionRequest request) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        Long targetUserId = HashIdUtil.decodeOrParse(userId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found or invalid user ID"));
        }
        if (currentUser.getUserId().equals(targetUserId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "You cannot connect with your own profile"));
        }
        UserDO targetUser = userDAO.findById(targetUserId).orElse(null);
        if (targetUser == null || targetUser.isUserBlocked()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "User not found"));
        }
        Optional<UserBlockDO> blockOpt = userBlockDAO.findByBlockerAndBlockedUser(currentUser, targetUser);
        blockOpt.ifPresent(userBlockDAO::delete);
        if (userBlockDAO.existsByBlockerAndBlockedUser(targetUser, currentUser)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "Unable to send connection request to this user"));
        }
        return sendConnectionRequest(userId, request);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<BlockedUserDTO>>> getBlockedUsers(int pageNo, int pageSize) {
        UserDO currentUser = userAuthContext.getAuthenticatedUser();
        int pageIndex = Math.max(0, pageNo - 1);
        int limit = Math.max(1, pageSize);
        Pageable pageRequest = PageRequest.of(pageIndex, limit);
        Page<UserBlockDO> blockPage = userBlockDAO.findByBlockerWithBlockedUser(currentUser, pageRequest);
        List<BlockedUserDTO> items = Collections.emptyList();
        if (blockPage != null && blockPage.hasContent()) {
            items = blockPage.getContent().stream()
                    .map(BlockedUserDTO::fromEntity)
                    .toList();
        }
        PageMetadata pageMeta = PageMetadata.builder()
                .pageNo(pageNo)
                .noOfRecords(pageSize)
                .totalPages(blockPage != null ? blockPage.getTotalPages() : 0)
                .totalRecords(blockPage != null ? blockPage.getTotalElements() : 0)
                .build();
        return ResponseEntity.ok(ApiResponse.success(200, "Blocked users retrieved successfully", items, pageMeta));
    }


    // ==========================================
    // Utility JSON Helper for Cross-Module Compatibility
    // ==========================================
    @Override
    public JSONObject createBasicJsonForUser(UserDO userDO) throws JSONException {
        JSONObject jsonObject = new JSONObject();
        if (userDO == null) {
            return jsonObject;
        }
        jsonObject.put(Constants.USER_ID, userDO.getUserId());
        jsonObject.put(Constants.FULL_NAME, userDO.getFullName());
        jsonObject.put(Constants.JOB_PROFILE_NAME, userDO.getJobProfileName());
        jsonObject.put(Constants.EMAIL_ADDRESS, userDO.getEmailAddress());
        jsonObject.put(Constants.GENDER, userDO.getGender());
        jsonObject.put(Constants.PROFILE_IMAGE_URL, getS3UrlSafe(userDO.getProfileImageUrl()));
        jsonObject.put(Constants.COVER_IMAGE_URL, getS3UrlSafe(userDO.getCoverImageUrl()));
        jsonObject.put(Constants.IS_EMAIL_VERIFED, userDO.isEmailVerified());
        jsonObject.put(Constants.IS_OPEN_FOR_LIVE_SESSION, userDO.isAvailableForSession());
        jsonObject.put(Constants.IS_VERIFIED_FROM_ADMIN_FOR_LIVE_SESSION, userDO.isMentorVerified());
        return jsonObject;
    }
    private UserProfileDTO stitchUserProfile(
            UserBaseProfileDTO baseProfile,
            UserDO targetUser,
            ProfileConnectionsDTO connectionsDTO,
            ProfileRatingsDTO ratingsDTO,
            ProfileJobsDTO jobsDTO,
            ReportDetailsDTO reportsDTO,
            List<ReportDetailsDTO> reportsReceivedList,
            boolean isOwnProfile,
            Integer completedSessionsCount) {

        if (baseProfile == null) {
            return UserProfileDTO.fromEntity(
                    targetUser,
                    connectionsDTO,
                    ratingsDTO,
                    jobsDTO,
                    reportsDTO,
                    reportsReceivedList,
                    isOwnProfile,
                    completedSessionsCount);
        }

        // Privacy rules: Hide emailAddress, mobileNumber, exact address if viewing another user's profile
        String email = isOwnProfile ? targetUser.getEmailAddress() : null;
        String mobile = isOwnProfile ? targetUser.getMobileNumber() : null;
        String address = isOwnProfile ? targetUser.getAddress() : null;

        // Profile completeness is only calculated and shown for the user's OWN profile
        Integer completeness = null;
        if (isOwnProfile) {
            UserProfileDTO fullForCompleteness = UserProfileDTO.fromEntity(targetUser, connectionsDTO, ratingsDTO, jobsDTO, reportsDTO, reportsReceivedList, true, completedSessionsCount);
            completeness = fullForCompleteness.getProfileCompleteness();
        }

        return UserProfileDTO.builder()
                .userId(baseProfile.getUserId())
                .fullName(baseProfile.getFullName())
                .emailAddress(email)
                .mobileNumber(mobile)
                .jobProfileName(baseProfile.getJobProfileName())
                .profileImageUrl(baseProfile.getProfileImageUrl())
                .coverImageUrl(baseProfile.getCoverImageUrl())
                .city(baseProfile.getCity())
                .state(baseProfile.getState())
                .country(baseProfile.getCountry())
                .address(address)
                .gender(baseProfile.getGender())
                .dob(baseProfile.getDob())
                .aboutMe(baseProfile.getAboutMe())
                .language(baseProfile.getLanguage())
                .userStatus(baseProfile.getUserStatus())
                .profileCompleteness(completeness)
                .linkedinUrl(baseProfile.getLinkedinUrl())
                .githubUrl(baseProfile.getGithubUrl())
                .portfolioUrl(baseProfile.getPortfolioUrl())
                .twitterUrl(baseProfile.getTwitterUrl())
                .sessionDetails(baseProfile.getSessionDetails())
                .connections(connectionsDTO)
                .ratings(ratingsDTO)
                .jobs(jobsDTO)
                .totalCompletedSessions(baseProfile.getTotalCompletedSessions())
                .mentorRating(baseProfile.getMentorRating())
                .rating(baseProfile.getRating())
                .reports(reportsDTO)
                .reportsReceived(reportsReceivedList)
                .skills(baseProfile.getSkills())
                .education(baseProfile.getEducation())
                .experiences(baseProfile.getExperiences())
                .achievements(baseProfile.getAchievements())
                .build();
    }
}
