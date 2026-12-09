package com.jobSifarish.admin.dao;

import com.jobSifarish.admin.entity.AdminUserModel;
import com.jobSifarish.admin.enums.AdminRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdminUserDAO extends JpaRepository<AdminUserModel, Long>, JpaSpecificationExecutor<AdminUserModel> {

    Optional<AdminUserModel> findByEmailAddressIgnoreCase(String emailAddress);

    boolean existsByEmployeeCode(String employeeCode);

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    boolean existsByMobileNumber(String mobileNumber);

    @Query("select count(a) from AdminUserModel a where a.role = :role and a.isActive = true and a.isUserBlocked = false and a.isDeleted = false")
    long countActiveByRole(@Param("role") AdminRole role);

    List<AdminUserModel> findByRoleAndIsActiveTrueAndIsUserBlockedFalseAndIsDeletedFalse(AdminRole role);
}
