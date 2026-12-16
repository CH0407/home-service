package com.homeservice.repository;

import com.homeservice.entity.PlatformConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 平台参数仓储。 */
public interface PlatformConfigRepository extends JpaRepository<PlatformConfig, String> {

    List<PlatformConfig> findAllByOrderByConfigKeyAsc();
}
