package com.homeservice.repository;

import com.homeservice.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 审计日志仓储；只追加、只读。 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            select a from AuditLog a
            where (:module is null or a.module = :module)
              and (:targetType is null or a.targetType = :targetType)
              and (:targetId is null or a.targetId = :targetId)
              and (:keyword is null
                   or lower(a.operatorUsername) like lower(concat('%', :keyword, '%')))
            order by a.createdAt desc
            """)
    Page<AuditLog> search(@Param("module") String module,
                          @Param("targetType") String targetType,
                          @Param("targetId") Long targetId,
                          @Param("keyword") String keyword,
                          Pageable pageable);
}
