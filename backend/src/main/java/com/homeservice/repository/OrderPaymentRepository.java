package com.homeservice.repository;

import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 支付单仓储。 */
public interface OrderPaymentRepository extends JpaRepository<OrderPayment, Long> {

    List<OrderPayment> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    Optional<OrderPayment> findByPaymentNo(String paymentNo);

    Optional<OrderPayment> findByIdAndOrderId(Long id, Long orderId);

    boolean existsByPaymentNo(String paymentNo);

    boolean existsByOrderId(Long orderId);

    boolean existsByOrderIdAndStatus(Long orderId, PaymentStatus status);
}
