package com.jobSifarish.user.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.VideoDO;

@Repository
public interface VideoDAO extends JpaRepository<VideoDO, Long> {

	@Query("select count(vd) from VideoDO vd")
	int getVideoCount();

	@Query("from VideoDO vd")
	Page<VideoDO> getVideoList(Pageable pageRequest);

}
