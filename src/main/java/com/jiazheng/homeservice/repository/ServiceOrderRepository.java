package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.ServiceOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户订单数据访问层
 */
public interface ServiceOrderRepository extends JpaRepository<ServiceOrder, Long> {

    /** 多条件分页查询：关键词（编号 / 姓名 / 电话）、状态、服务时间区间 */
    @Query("""
            select o from ServiceOrder o
            where (:keyword is null
                   or o.orderNo like concat('%', :keyword, '%')
                   or o.customerName like concat('%', :keyword, '%')
                   or o.customerPhone like concat('%', :keyword, '%'))
              and (:status is null or o.status = :status)
              and (:start is null or o.serviceTime >= :start)
              and (:end is null or o.serviceTime <= :end)
            """)
    Page<ServiceOrder> search(@Param("keyword") String keyword,
                              @Param("status") String status,
                              @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end,
                              Pageable pageable);

    /** 查询最新的 5 条订单（用于工作台展示） */
    List<ServiceOrder> findFirst5ByOrderByIdDesc();

    /** 按订单状态分组统计数量 */
    @Query("select o.status, count(o) from ServiceOrder o group by o.status")
    List<Object[]> countGroupByStatus();

    /** 按服务分类分组统计订单数量 */
    @Query("select o.item.category, count(o) from ServiceOrder o group by o.item.category order by count(o) desc")
    List<Object[]> countGroupByCategory();

    /** 服务项目订单量排行（传入 Pageable 取前 N） */
    @Query("select o.item.name, count(o) from ServiceOrder o group by o.item.name order by count(o) desc")
    List<Object[]> findTopItemNames(Pageable pageable);

    /** 按月汇总有效订单金额（排除已取消订单） */
    @Query("""
            select extract(year from o.serviceTime), extract(month from o.serviceTime), sum(o.totalAmount)
            from ServiceOrder o
            where o.status <> '已取消' and o.serviceTime >= :start
            group by extract(year from o.serviceTime), extract(month from o.serviceTime)
            order by extract(year from o.serviceTime), extract(month from o.serviceTime)
            """)
    List<Object[]> sumMonthlyRevenue(@Param("start") LocalDateTime start);

    /** 有效订单总金额（排除已取消订单） */
    @Query("select coalesce(sum(o.totalAmount), 0) from ServiceOrder o where o.status <> '已取消'")
    BigDecimal sumRevenue();

    /** 按状态统计数量 */
    long countByStatus(String status);

    /** 统计非指定状态的订单数量 */
    long countByStatusNot(String status);
}
