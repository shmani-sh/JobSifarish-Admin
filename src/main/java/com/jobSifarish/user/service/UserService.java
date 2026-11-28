package com.jobSifarish.user.service;

import com.jobSifarish.dto.dashboard.DashboardCountsResponse;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.user.dto.*;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.user.entity.UserFriendListDO;
import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface UserService {

    ResponseEntity<ApiResponse<LoginResponse>> login(LoginRequest loginRequest);

    ResponseEntity<ApiResponse<RefreshTokenResponse>> refreshToken(RefreshTokenRequest request);

    ResponseEntity<ApiResponse<Void>> logout(RefreshTokenRequest request);

    ResponseEntity<ApiResponse<DashboardCountsResponse>> getDashboardCounts();

    ResponseEntity<ApiResponse<Void>> signup(SignupRequest registerUser);

    ResponseEntity<ApiResponse<Void>> sendOtp(OtpSendRequest request);

    ResponseEntity<ApiResponse<LoginResponse>> validateOtp(OtpValidateRequest request);

    ResponseEntity<ApiResponse<Boolean>> checkEmailAvailability(ValidateEmailRequest request);

    ResponseEntity<ApiResponse<UserProfileDTO>> getLoggedInUserProfile();

    ResponseEntity<ApiResponse<UserProfileDTO>> updateAuthenticatedUserProfile(UpdateProfileRequest request);

    ResponseEntity<ApiResponse<UserProfileDTO>> syncSkills(SkillsSyncRequest request);

    ResponseEntity<ApiResponse<EducationDTO>> addEducation(EducationRequest request);

    ResponseEntity<ApiResponse<EducationDTO>> updateEducation(String educationId, EducationRequest request);

    ResponseEntity<ApiResponse<Void>> deleteEducation(String educationId);

    ResponseEntity<ApiResponse<ExperienceDTO>> addExperience(ExperienceRequest request);

    ResponseEntity<ApiResponse<ExperienceDTO>> updateExperience(String experienceId, ExperienceRequest request);

    ResponseEntity<ApiResponse<Void>> deleteExperience(String experienceId);

    ResponseEntity<ApiResponse<ProjectDTO>> addProject(String experienceId, ProjectRequest request);

    ResponseEntity<ApiResponse<ProjectDTO>> updateProject(String projectId, ProjectRequest request);

    ResponseEntity<ApiResponse<Void>> deleteProject(String projectId);

    ResponseEntity<ApiResponse<ProjectDTO>> getProjectById(String projectId);

    ResponseEntity<ApiResponse<List<ProjectDTO>>> getUserProjects(String experienceId);

    ResponseEntity<ApiResponse<AchievementDTO>> addAchievement(AchievementRequest request);

    ResponseEntity<ApiResponse<AchievementDTO>> updateAchievement(String achievementId, AchievementRequest request);

    ResponseEntity<ApiResponse<Void>> deleteAchievement(String achievementId);

    ResponseEntity<ApiResponse<UserProfileDTO>> getUserProfileByUserId(String identifier);

    // Live Session Settings & Controls
    ResponseEntity<ApiResponse<ProfileSessionDTO>> toggleSessionAvailability();
    ResponseEntity<ApiResponse<ProfileSessionDTO>> updateSessionPricing(SessionPricingRequest request);
    ResponseEntity<ApiResponse<MentorVerificationResponseDTO>> requestMentorVerification(MentorVerificationRequestDTO request);

    // Reviews & Ratings
    ResponseEntity<ApiResponse<RatingReviewDTO>> submitUserRating(String targetUserIdentifier, RatingRequest request);
    ResponseEntity<ApiResponse<List<RatingReviewDTO>>> getUserRatings(String userIdentifier, int pageNo, int pageSize);
    ResponseEntity<ApiResponse<List<RatingReviewDTO>>> getMyRatings(int pageNo, int pageSize);

    // Reports & Dispute Resolution
    ResponseEntity<ApiResponse<ReportDetailsDTO>> reportUser(String targetUserIdentifier, ReportRequest request);
    ResponseEntity<ApiResponse<ReportDetailsDTO>> withdrawReport(String reportIdentifier, WithdrawReportRequest request);
    ResponseEntity<ApiResponse<List<ReportDetailsDTO>>> getReceivedReports(int pageNo, int pageSize);
    ResponseEntity<ApiResponse<List<ReportDetailsDTO>>> getFiledReports(int pageNo, int pageSize);
    ResponseEntity<ApiResponse<DiscussionMessageDTO>> sendDiscussionMessage(String reportIdentifier, DiscussionMessageRequest request);
    ResponseEntity<ApiResponse<List<DiscussionMessageDTO>>> getDiscussionMessages(String reportIdentifier, int pageNo, int pageSize);
    ResponseEntity<ApiResponse<List<DiscussionMessageDTO>>> getDiscussionMessages(String reportIdentifier);

    // Modern Phase 2 Connection APIs
    ResponseEntity<ApiResponse<ConnectionItemDTO>> sendConnectionRequest(String targetUserId, SendConnectionRequest request);

    ResponseEntity<ApiResponse<ConnectionItemDTO>> acceptConnectionRequest(String requestId);

    ResponseEntity<ApiResponse<Void>> rejectConnectionRequest(String requestId);

    ResponseEntity<ApiResponse<Void>> withdrawConnectionRequest(String requestId);

    ResponseEntity<ApiResponse<Void>> removeConnection(String connectionUserId);

    ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> getMyActiveConnections(int pageNo, int pageSize, String query);

    ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> getReceivedConnectionRequests(int pageNo, int pageSize);

    ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> getSentConnectionRequests(int pageNo, int pageSize);

    ResponseEntity<ApiResponse<List<SuggestedConnectionDTO>>> getSuggestedConnections(int pageNo, int pageSize, String query);

    ResponseEntity<ApiResponse<Void>> dismissSuggestedConnection(String targetUserId);

    // Full-Fledged User Search & Advanced Filter API
    ResponseEntity<ApiResponse<List<ConnectionItemDTO>>> searchUsers(int pageNo, int pageSize, String sortBy, String sortOrder, UserSearchFilterRequest filterRequest);

    // User Blocking & Privacy APIs
    ResponseEntity<ApiResponse<Void>> blockUser(String userId, BlockUserRequest request);

    ResponseEntity<ApiResponse<Void>> unblockUser(String userId);

    ResponseEntity<ApiResponse<ConnectionItemDTO>> unblockAndSendConnectionRequest(String userId, SendConnectionRequest request);

    ResponseEntity<ApiResponse<List<BlockedUserDTO>>> getBlockedUsers(int pageNo, int pageSize);

    // Utility helper used across payment and job modules
    JSONObject createBasicJsonForUser(UserDO userDO) throws JSONException;
}
