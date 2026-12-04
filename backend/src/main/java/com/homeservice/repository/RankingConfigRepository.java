package com.homeservice.repository;

import com.homeservice.entity.RankingConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 服务人员排名参数配置仓储。 */
public interface RankingConfigRepository extends JpaRepository<RankingConfig, String> {

    List<RankingConfig> findAllByOrderByConfigKeyAsc();
}
