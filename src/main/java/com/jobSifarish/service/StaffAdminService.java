package com.jobSifarish.service;

import com.jobSifarish.dto.StaffRoleUpdateRequestDTO;
import com.jobSifarish.dto.UserDetailDTO;
import com.jobSifarish.dto.UserStatusUpdateRequestDTO;
import com.jobSifarish.dto.UserSummaryDTO;
import org.springframework.data.domain.Page;

public interface StaffAdminService {

    Page<UserSummaryDTO> listStaff(String query, String role, String status, String sortBy, String sortDir,
                                   int pageNo, int noOfRecords);

    UserDetailDTO getStaffDetail(String identifier);

    UserSummaryDTO updateStaffStatus(String identifier, UserStatusUpdateRequestDTO request);

    UserDetailDTO updateStaffRole(String identifier, StaffRoleUpdateRequestDTO request);
}
