package com.homeservice.repository;

import com.homeservice.entity.Evaluation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 服务评价仓储。 */
public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

    boolean existsByOrderId(Long orderId);

    Optional<Evaluation> findByOrderId(Long orderId);

    List<Evaluation> findByOrderIdIn(Collection<Long> orderIds);

    Page<Evaluation> findByStaffIdOrderByCreatedAtDesc(Long staffId, Pageable pageable);

    @Query("select avg(e.rating) from Evaluation e where e.staffId = :staffId")
    Double averageRating(@Param("staffId") Long staffId);
}
