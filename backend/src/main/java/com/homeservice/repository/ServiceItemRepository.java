package com.homeservice.repository;

import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ServiceItemStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 服务项目仓储。 */
public interface ServiceItemRepository extends JpaRepository<ServiceItem, Long> {

    /** 接单时对项目加悲观写锁，串行化同一项目的时段占用判断。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from ServiceItem i where i.id = :id")
    Optional<ServiceItem> findByIdForUpdate(@Param("id") Long id);

    /** 原子累加成交量，避免读-改-写丢失更新。 */
    @Modifying(flushAutomatically = true)
    @Query("update ServiceItem i set i.salesCount = i.salesCount + 1 where i.id = :id")
    int incrementSalesCount(@Param("id") Long id);

    Optional<ServiceItem> findByCategoryIdAndName(Long categoryId, String name);

    List<ServiceItem> findByStatusOrderByIdAsc(ServiceItemStatus status);

    boolean existsByCategoryIdAndName(Long categoryId, String name);

    boolean existsByCategoryIdAndNameAndIdNot(Long categoryId, String name, Long id);

    List<ServiceItem> findTop5ByOrderBySalesCountDesc();

    @Query("""
            select i from ServiceItem i
            where (:status is null or i.status = :status)
              and (:categoryId is null or i.categoryId = :categoryId)
              and (:keyword is null
                   or lower(i.name) like lower(concat('%', :keyword, '%'))
                   or lower(i.summary) like lower(concat('%', :keyword, '%')))
            """)
    Page<ServiceItem> search(@Param("status") ServiceItemStatus status,
                             @Param("categoryId") Long categoryId,
                             @Param("keyword") String keyword,
                             Pageable pageable);

    /** 公开项目列表：先取全部匹配项，再按综合排序在内存中计算并分页。 */
    @Query("""
            select i from ServiceItem i
            where i.status = :status
              and (:categoryId is null or i.categoryId = :categoryId)
              and (:keyword is null
                   or lower(i.name) like lower(concat('%', :keyword, '%'))
                   or lower(i.summary) like lower(concat('%', :keyword, '%')))
            """)
    List<ServiceItem> searchList(@Param("status") ServiceItemStatus status,
                                 @Param("categoryId") Long categoryId,
                                 @Param("keyword") String keyword);

    /** 服务人员查看自己创建的服务项目（含草稿与审核状态）。 */
    @Query("""
            select i from ServiceItem i
            where i.ownerStaffId = :ownerStaffId
              and (:status is null or i.status = :status)
              and (:categoryId is null or i.categoryId = :categoryId)
              and (:keyword is null
                   or lower(i.name) like lower(concat('%', :keyword, '%'))
                   or lower(i.summary) like lower(concat('%', :keyword, '%')))
            """)
    Page<ServiceItem> searchByOwner(@Param("ownerStaffId") Long ownerStaffId,
                                    @Param("status") ServiceItemStatus status,
                                    @Param("categoryId") Long categoryId,
                                    @Param("keyword") String keyword,
                                    Pageable pageable);

    @Query("""
            select i.categoryId as categoryId, count(i) as total
            from ServiceItem i
            group by i.categoryId
            """)
    List<CategoryCount> countGroupByCategory();

    /** 分类项目数聚合投影。 */
    interface CategoryCount {
        Long getCategoryId();

        long getTotal();
    }
}
