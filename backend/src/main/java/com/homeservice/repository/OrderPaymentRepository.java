package com.homeservice.repository;

import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

/** 支付单仓储。 */
public interface OrderPaymentRepository extends JpaRepository<OrderPayment, Long> {

    List<OrderPayment> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    List<OrderPayment> findByOrderIdAndStatus(Long orderId, PaymentStatus status);

    Optional<OrderPayment> findByPaymentNo(String paymentNo);

    Optional<OrderPayment> findByIdAndOrderId(Long id, Long orderId);

    boolean existsByPaymentNo(String paymentNo);

    boolean existsByOrderId(Long orderId);

    boolean existsByOrderIdAndStatus(Long orderId, PaymentStatus status);

    @Query("""
            select coalesce(sum(p.amountFen), 0) from OrderPayment p
            where p.status = :paymentStatus
              and p.orderId in (select o.id from ServiceOrder o where o.status = :orderStatus)
            """)
    Long sumAmountForOrderStatus(@Param("paymentStatus") PaymentStatus paymentStatus,
                                 @Param("orderStatus") com.homeservice.entity.enums.OrderStatus orderStatus);

    @Query("""
            select coalesce(sum(p.amountFen), 0) from OrderPayment p
            where p.status = :paymentStatus
              and p.orderId in (select o.id from ServiceOrder o
                                where o.userId = :userId and o.status = :orderStatus)
            """)
    Long sumAmountForUserOrderStatus(@Param("userId") Long userId,
                                     @Param("paymentStatus") PaymentStatus paymentStatus,
                                     @Param("orderStatus") com.homeservice.entity.enums.OrderStatus orderStatus);

    @Query("""
            select coalesce(sum(p.amountFen), 0) from OrderPayment p
            where p.status = :paymentStatus
              and p.orderId in (select o.id from ServiceOrder o
                                where o.status = :orderStatus
                                  and o.completedAt >= :start and o.completedAt < :end)
            """)
    Long sumAmountForCompletedBetween(@Param("paymentStatus") PaymentStatus paymentStatus,
                                      @Param("orderStatus") com.homeservice.entity.enums.OrderStatus orderStatus,
                                      @Param("start") LocalDateTime start,
                                      @Param("end") LocalDateTime end);
}
