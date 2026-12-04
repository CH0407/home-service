package com.homeservice.repository;

import com.homeservice.entity.EvaluationReport;
import com.homeservice.entity.enums.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 评价举报仓储。 */
public interface EvaluationReportRepository extends JpaRepository<EvaluationReport, Long> {

    boolean existsByEvaluationIdAndReporterUserId(Long evaluationId, Long reporterUserId);

    Page<EvaluationReport> findByStatusOrderByCreatedAtDesc(ReportStatus status, Pageable pageable);

    Page<EvaluationReport> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** 某服务人员已成立（VALID）的举报，用于从评分统计中剔除对应评价。 */
    List<EvaluationReport> findByStaffIdAndStatus(Long staffId, ReportStatus status);

    long countByStaffIdAndStatus(Long staffId, ReportStatus status);
}
