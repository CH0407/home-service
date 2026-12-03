package com.homeservice.repository;

import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 订单仓储。 */
public interface ServiceOrderRepository extends JpaRepository<ServiceOrder, Long> {

    boolean existsByOrderNo(String orderNo);

    boolean existsByItemId(Long itemId);

    boolean existsByStaffId(Long staffId);

    Optional<ServiceOrder> findByIdAndUserId(Long id, Long userId);

    List<ServiceOrder> findTop3ByOrderByCreatedAtDesc();

    @Query("""
            select o from ServiceOrder o
            where o.userId = :userId
              and (:status is null or o.status = :status)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.contactName) like lower(concat('%', :keyword, '%')))
            order by o.createdAt desc
            """)
    Page<ServiceOrder> searchByUser(@Param("userId") Long userId,
                                    @Param("status") OrderStatus status,
                                    @Param("keyword") String keyword,
                                    Pageable pageable);

    @Query("""
            select o from ServiceOrder o
            where (:status is null or o.status = :status)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.contactName) like lower(concat('%', :keyword, '%')))
            order by o.createdAt desc
            """)
    Page<ServiceOrder> searchAll(@Param("status") OrderStatus status,
                                 @Param("keyword") String keyword,
                                 Pageable pageable);

    @Query("""
            select o.status as status, count(o) as total
            from ServiceOrder o
            group by o.status
            """)
    List<StatusCount> countGroupByStatus();

    @Query("select coalesce(sum(o.totalAmountFen), 0) from ServiceOrder o where o.status = :status")
    Long sumAmountByStatus(@Param("status") OrderStatus status);

    @Query("""
            select coalesce(sum(o.totalAmountFen), 0) from ServiceOrder o
            where o.status = :status
              and o.completedAt >= :start and o.completedAt < :end
            """)
    Long sumAmountBetween(@Param("status") OrderStatus status,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end);

    long countByStatus(OrderStatus status);

    /** 状态分布聚合投影。 */
    interface StatusCount {
        OrderStatus getStatus();

        long getTotal();
    }
}
