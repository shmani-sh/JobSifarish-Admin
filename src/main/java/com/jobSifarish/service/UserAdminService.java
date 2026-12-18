package com.jobSifarish.service;

import com.jobSifarish.dto.*;
import org.springframework.data.domain.Page;

public interface UserAdminService {

    Page<UserSummaryDTO> getUsers(String query, String role, String status, Boolean mentorVerified,
                                  Boolean emailVerified, String sortBy, String sortDir, int pageNo, int noOfRecords);

    /** Same, with the analysis filters (joined, last seen, activity, place, mentor/learner, payments...). */
    Page<UserSummaryDTO> getUsers(String query, String role, String status, Boolean mentorVerified, Boolean emailVerified,
                                  com.jobSifarish.analytics.UserFilter filter, String sortBy, String sortDir, int pageNo, int noOfRecords);

    UserDetailDTO getUserDetail(String identifier);

    UserSummaryDTO updateUserStatus(String identifier, UserStatusUpdateRequestDTO request);

    UserSummaryDTO softDelete(String identifier, String remarks);

    UserSummaryDTO restore(String identifier, String remarks);

    UserDetailDTO updateUserProfile(String identifier, UserProfileUpdateRequestDTO request);

    UserDetailDTO getSelfProfile();

    UserDetailDTO updateSelfProfile(UserProfileUpdateRequestDTO dto);

    UserStrikeSummaryDTO getUserStrikes(String identifier, int pageNo, int noOfRecords);

    UserSummaryDTO clearBookingCooldown(String identifier, String remarks);
}
