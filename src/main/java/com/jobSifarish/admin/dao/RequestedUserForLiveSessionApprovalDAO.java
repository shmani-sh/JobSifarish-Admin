package com.jobSifarish.admin.dao;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.RequestedUserForLiveSessionApprovalDO;

@Repository
public interface RequestedUserForLiveSessionApprovalDAO
		extends JpaRepository<RequestedUserForLiveSessionApprovalDO, Long>,
		JpaSpecificationExecutor<RequestedUserForLiveSessionApprovalDO> {

	@Query("from RequestedUserForLiveSessionApprovalDO rlsa")
	Page<RequestedUserForLiveSessionApprovalDO> getRequestedUserList(Pageable pageRequest);

	Optional<RequestedUserForLiveSessionApprovalDO> findByRequestedUserDO_UserId(Long userId);

	Optional<RequestedUserForLiveSessionApprovalDO> findByRequestedUserDO_EmailAddress(String email);
}
