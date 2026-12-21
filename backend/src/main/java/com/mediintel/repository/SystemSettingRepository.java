package com.mediintel.repository;

import com.mediintel.entity.SystemSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SystemSettingRepository extends JpaRepository<SystemSetting, Long> {
    Optional<SystemSetting> findBySettingKeyIgnoreCase(String settingKey);
    List<SystemSetting> findAllByOrderBySettingKeyAsc();
}
