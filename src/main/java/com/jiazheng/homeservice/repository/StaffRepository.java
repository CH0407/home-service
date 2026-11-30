package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.Staff;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 服务人员数据访问层
 */
public interface StaffRepository extends JpaRepository<Staff, Long> {

    /** 多条件分页查询：关键词（姓名 / 电话）、服务类型、在职状态 */
    @Query("""
            select s from Staff s
            where (:keyword is null
                   or s.name like concat('%', :keyword, '%')
                   or s.phone like concat('%', :keyword, '%'))
              and (:serviceType is null or s.serviceType = :serviceType)
              and (:status is null or s.status = :status)
            """)
    Page<Staff> search(@Param("keyword") String keyword,
                       @Param("serviceType") String serviceType,
                       @Param("status") String status,
                       Pageable pageable);

    /** 查询指定状态的服务人员 */
    List<Staff> findByStatusOrderByIdDesc(String status);
}
