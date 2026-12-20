package com.homeservice.repository;

import com.homeservice.entity.StaffApplication;
import com.homeservice.entity.enums.ApplicationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 入驻申请仓储。 */
public interface StaffApplicationRepository extends JpaRepository<StaffApplication, Long> {

    Optional<StaffApplication> findFirstByUserIdOrderBySubmittedAtDescIdDesc(Long userId);

    List<StaffApplication> findByUserIdOrderBySubmittedAtDescIdDesc(Long userId);

    boolean existsByUserIdAndStatusIn(Long userId, Collection<ApplicationStatus> statuses);

    List<StaffApplication> findByIdIn(Collection<Long> ids);

    List<StaffApplication> findByIdCardIsNotNull();

    @Query("""
            select a from StaffApplication a
            where (:status is null or a.status = :status)
              and (:serviceType is null or a.serviceType = :serviceType)
              and (:keyword is null
                   or lower(a.name) like lower(concat('%', :keyword, '%'))
                   or lower(a.phone) like lower(concat('%', :keyword, '%')))
            order by a.submittedAt desc
            """)
    Page<StaffApplication> search(@Param("status") ApplicationStatus status,
                                  @Param("serviceType") String serviceType,
                                  @Param("keyword") String keyword,
                                  Pageable pageable);
}
