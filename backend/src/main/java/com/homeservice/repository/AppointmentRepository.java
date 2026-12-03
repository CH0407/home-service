package com.homeservice.repository;

import com.homeservice.entity.Appointment;
import com.homeservice.entity.enums.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** 预约仓储。 */
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    Optional<Appointment> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    List<Appointment> findTop3ByUserIdOrderByCreatedAtDesc(Long userId);

    List<Appointment> findTop3ByOrderByCreatedAtDesc();

    @Query("""
            select a from Appointment a
            where a.userId = :userId
              and (:status is null or a.status = :status)
              and (:serviceDate is null or a.serviceDate = :serviceDate)
              and (:keyword is null
                   or lower(a.customerName) like lower(concat('%', :keyword, '%'))
                   or lower(a.customerPhone) like lower(concat('%', :keyword, '%')))
            order by a.createdAt desc
            """)
    Page<Appointment> searchByUser(@Param("userId") Long userId,
                                   @Param("status") AppointmentStatus status,
                                   @Param("serviceDate") LocalDate serviceDate,
                                   @Param("keyword") String keyword,
                                   Pageable pageable);
}
