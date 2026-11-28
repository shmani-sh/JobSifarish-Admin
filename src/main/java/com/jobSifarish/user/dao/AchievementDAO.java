package com.jobSifarish.user.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.jobSifarish.user.entity.AchievementDO;

@Repository
public interface AchievementDAO extends JpaRepository<AchievementDO, Long> {

}
