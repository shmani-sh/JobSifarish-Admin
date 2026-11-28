package com.jobSifarish.user.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.PermissionDO;


@Repository
public interface PermissionDAO extends JpaRepository<PermissionDO, Long> {

	@Query(value ="SELECT acesses FROM permissiondo u WHERE u.role = ?1",nativeQuery = true )
	List<String> findByRole(String role);

}
