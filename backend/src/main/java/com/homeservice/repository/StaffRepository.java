package com.homeservice.repository;

import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.StaffStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

/** 服务人员仓储。 */
public interface StaffRepository extends JpaRepository<Staff, Long> {

    Optional<Staff> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    @Query("""
            select s from Staff s
            where s.status in :statuses
              and s.blockedFlag = false
              and (:serviceType is null or s.serviceType = :serviceType)
              and (:keyword is null
                   or lower(s.name) like lower(concat('%', :keyword, '%'))
                   or lower(s.phone) like lower(concat('%', :keyword, '%')))
            """)
    Page<Staff> searchPublic(@Param("statuses") Collection<StaffStatus> statuses,
                             @Param("serviceType") String serviceType,
                             @Param("keyword") String keyword,
                             Pageable pageable);

    @Query("""
            select s from Staff s
            where (:status is null or s.status = :status)
              and (:serviceType is null or s.serviceType = :serviceType)
              and (:keyword is null
                   or lower(s.name) like lower(concat('%', :keyword, '%'))
                   or lower(s.phone) like lower(concat('%', :keyword, '%')))
            """)
    Page<Staff> searchAll(@Param("status") StaffStatus status,
                          @Param("serviceType") String serviceType,
                          @Param("keyword") String keyword,
                          Pageable pageable);
}
