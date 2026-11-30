package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.Appointment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 预约记录数据访问层
 */
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    /** 多条件分页查询：关键词（姓名 / 电话）、状态、预约日期 */
    @Query("""
            select a from Appointment a
            where (:keyword is null
                   or a.customerName like concat('%', :keyword, '%')
                   or a.customerPhone like concat('%', :keyword, '%'))
              and (:status is null or a.status = :status)
              and (:serviceDate is null or a.serviceDate = :serviceDate)
            """)
    Page<Appointment> search(@Param("keyword") String keyword,
                             @Param("status") String status,
                             @Param("serviceDate") LocalDate serviceDate,
                             Pageable pageable);

    /** 按状态统计数量 */
    long countByStatus(String status);

    /** 查询最新的 5 条预约（用于工作台展示） */
    List<Appointment> findFirst5ByOrderByIdDesc();
}
