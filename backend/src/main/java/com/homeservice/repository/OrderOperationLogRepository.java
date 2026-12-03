package com.homeservice.repository;

import com.homeservice.entity.OrderOperationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 订单轨迹仓储；只追加。 */
public interface OrderOperationLogRepository extends JpaRepository<OrderOperationLog, Long> {

    List<OrderOperationLog> findByOrderIdOrderByCreatedAtAsc(Long orderId);

    @Modifying
    @Query("delete from OrderOperationLog l where l.orderId = :orderId")
    void deleteByOrderId(@Param("orderId") Long orderId);
}
