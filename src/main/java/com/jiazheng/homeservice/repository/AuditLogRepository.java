package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 审核操作日志数据访问层
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /** 关键词分页查询：匹配操作人 / 操作类型 / 申请对象 */
    @Query("""
            select l from AuditLog l
            where (:keyword is null
                   or l.operatorUsername like concat('%', :keyword, '%')
                   or l.operatorName like concat('%', :keyword, '%')
                   or l.action like concat('%', :keyword, '%')
                   or l.targetName like concat('%', :keyword, '%'))
            """)
    Page<AuditLog> search(@Param("keyword") String keyword, Pageable pageable);

    /** 某条申请的全部审核日志 */
    List<AuditLog> findByTargetTypeAndTargetIdOrderByIdDesc(String targetType, Long targetId);

    /** 最近几条审核日志 */
    List<AuditLog> findTop5ByOrderByIdDesc();

    /** 查询指定时间之后的审核日志，用于管理后台月度趋势统计 */
    List<AuditLog> findByCreatedAtGreaterThanEqualOrderByIdAsc(LocalDateTime start);
}
