package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.StaffApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 家政人员入驻申请数据访问层
 */
public interface StaffApplicationRepository extends JpaRepository<StaffApplication, Long> {

    /** 管理端多条件分页查询：关键词匹配姓名 / 电话 / 身份证号，状态可选 */
    @Query("""
            select a from StaffApplication a
            where (:keyword is null
                   or a.name like concat('%', :keyword, '%')
                   or a.phone like concat('%', :keyword, '%')
                   or a.idCard like concat('%', :keyword, '%'))
              and (:status is null or a.status = :status)
            """)
    Page<StaffApplication> search(@Param("keyword") String keyword,
                                  @Param("status") String status,
                                  Pageable pageable);

    /** 统计某一状态的申请数量 */
    long countByStatus(String status);

    /** 查询某用户最近一次提交的申请 */
    Optional<StaffApplication> findFirstByUserIdOrderByIdDesc(Long userId);

    /** 查询某用户的全部申请 */
    List<StaffApplication> findByUserIdOrderByIdDesc(Long userId);
}
