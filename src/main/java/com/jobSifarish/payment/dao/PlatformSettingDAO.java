package com.jobSifarish.payment.dao;

import com.jobSifarish.payment.entity.PlatformSettingDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlatformSettingDAO extends JpaRepository<PlatformSettingDO, Long> {

    Optional<PlatformSettingDO> findBySettingKey(String settingKey);
}
