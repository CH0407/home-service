package com.homeservice.repository;

import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.ScoreLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 服务人员排名得分仓储。 */
public interface StaffScoreRepository extends JpaRepository<StaffScore, Long> {

    Optional<StaffScore> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    List<StaffScore> findByUserIdIn(Collection<Long> userIds);

    @Query("""
            select sc from StaffScore sc
            where (:level is null or sc.level = :level)
              and (:frozen is null or sc.frozen = :frozen)
              and (:keyword is null or exists (
                  select 1 from Staff s
                  where s.userId = sc.userId
                    and (lower(s.name) like lower(concat('%', :keyword, '%'))
                         or s.phone like concat('%', :keyword, '%'))
              ))
            """)
    Page<StaffScore> search(@Param("level") ScoreLevel level,
                            @Param("frozen") Boolean frozen,
                            @Param("keyword") String keyword,
                            Pageable pageable);
}
