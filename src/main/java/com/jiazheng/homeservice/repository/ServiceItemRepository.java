package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.ServiceItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 服务项目数据访问层
 */
public interface ServiceItemRepository extends JpaRepository<ServiceItem, Long> {

    /** 多条件分页查询：关键词（名称 / 分类）、分类、上架状态 */
    @Query("""
            select i from ServiceItem i
            where (:keyword is null
                   or i.name like concat('%', :keyword, '%')
                   or i.category like concat('%', :keyword, '%'))
              and (:category is null or i.category = :category)
              and (:status is null or i.status = :status)
            """)
    Page<ServiceItem> search(@Param("keyword") String keyword,
                             @Param("category") String category,
                             @Param("status") String status,
                             Pageable pageable);

    /** 查询已上架项目（按 ID 倒序） */
    List<ServiceItem> findByStatusOrderByIdDesc(String status);
}
