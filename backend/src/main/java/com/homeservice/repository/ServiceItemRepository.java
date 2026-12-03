package com.homeservice.repository;

import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ServiceItemStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 服务项目仓储。 */
public interface ServiceItemRepository extends JpaRepository<ServiceItem, Long> {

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
                   or lower(i.name) like lower(concat('%', :keyword, '%')))
            """)
    Page<ServiceItem> search(@Param("status") ServiceItemStatus status,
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
