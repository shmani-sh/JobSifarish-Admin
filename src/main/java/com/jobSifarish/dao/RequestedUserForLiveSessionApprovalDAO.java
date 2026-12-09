package com.jobSifarish.dao;

import com.jobSifarish.user.entity.RequestedUserForLiveSessionApprovalDO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RequestedUserForLiveSessionApprovalDAO
        extends JpaRepository<RequestedUserForLiveSessionApprovalDO, Long>,
        JpaSpecificationExecutor<RequestedUserForLiveSessionApprovalDO> {
    long countByStatus(String status);


    @Query("from RequestedUserForLiveSessionApprovalDO rlsa")
    Page<RequestedUserForLiveSessionApprovalDO> getRequestedUserList(Pageable pageRequest);

    Optional<RequestedUserForLiveSessionApprovalDO> findByRequestedUserDO_UserId(Long userId);

    Optional<RequestedUserForLiveSessionApprovalDO> findByRequestedUserDO_EmailAddress(String email);

    Optional<RequestedUserForLiveSessionApprovalDO> findByRequestedUserDO_EmailAddressIgnoreCase(String email);
}
