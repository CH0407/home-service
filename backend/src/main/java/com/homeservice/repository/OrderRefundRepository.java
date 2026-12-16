package com.homeservice.repository;

import com.homeservice.entity.OrderRefund;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 退款单仓储。 */
public interface OrderRefundRepository extends JpaRepository<OrderRefund, Long> {

    List<OrderRefund> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    boolean existsByOrderId(Long orderId);

    boolean existsByRefundNo(String refundNo);
}
