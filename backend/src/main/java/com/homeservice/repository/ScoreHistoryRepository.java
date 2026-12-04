package com.homeservice.repository;

import com.homeservice.entity.ScoreHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** 服务人员排名得分历史仓储，只追加。 */
public interface ScoreHistoryRepository extends JpaRepository<ScoreHistory, Long> {

    Page<ScoreHistory> findByUserId(Long userId, Pageable pageable);
}
