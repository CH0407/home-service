package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.RefundCreateRequest;
import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.OrderRefund;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.OrderRefundRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.security.AuthUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefundServiceTest {

    @Mock
    private ServiceOrderRepository orderRepository;
    @Mock
    private OrderPaymentRepository paymentRepository;
    @Mock
    private OrderRefundRepository refundRepository;
    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private RefundService refundService;

    @Test
    @DisplayName("list：订单不存在返回 80001")
    void listShouldFailWhenOrderMissing() {
        when(orderRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> refundService.list(1L))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(80001);
    }

    @Test
    @DisplayName("list：返回订单退款记录")
    void listShouldReturnRefunds() {
        when(orderRepository.findById(1L)).thenReturn(Optional.of(new ServiceOrder()));
        OrderRefund refund = refund();
        when(refundRepository.findByOrderIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(refund));

        var list = refundService.list(1L);

        assertThat(list).singleElement()
                .satisfies(r -> assertThat(r.amountFen()).isEqualTo(200L));
    }

    @Test
    @DisplayName("create：无成功支付记录返回 110002")
    void createShouldFailWithoutSuccessfulPayment() {
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order(null)));
        OrderPayment pending = payment(1000L, PaymentStatus.PENDING);
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(pending));

        assertThatThrownBy(() -> refundService.create(admin(), 1L, new RefundCreateRequest(200L, "退款")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(110002);
    }

    @Test
    @DisplayName("create：金额超出可退范围返回 110001")
    void createShouldRejectOverRefund() {
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order(800L)));
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(payment(1000L, PaymentStatus.SUCCESS)));

        assertThatThrownBy(() -> refundService.create(admin(), 1L, new RefundCreateRequest(300L, "退款")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(110001);
    }

    @Test
    @DisplayName("create：成功生成退款单并累加订单已退金额")
    void createShouldSaveRefundAndUpdateOrder() {
        ServiceOrder order = order(null);
        OrderPayment payment = payment(1000L, PaymentStatus.SUCCESS);
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(payment));
        when(refundRepository.save(any(OrderRefund.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = refundService.create(admin(), 1L, new RefundCreateRequest(300L, " 部分退款 "));

        assertThat(response.amountFen()).isEqualTo(300L);
        assertThat(response.reason()).isEqualTo("部分退款");
        assertThat(order.getRefundedFen()).isEqualTo(300L);
        verify(orderRepository).save(order);
        verify(auditLogService).record(
                any(AuthUser.class),
                org.mockito.ArgumentMatchers.eq("ORDER"),
                org.mockito.ArgumentMatchers.eq("REFUND"),
                org.mockito.ArgumentMatchers.eq("SERVICE_ORDER"),
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.contains("300 分"));
    }

    @Test
    @DisplayName("create：已完成订单不允许退款（含部分退款），返回 80002")
    void createShouldRejectCompletedOrder() {
        ServiceOrder order = order(null);
        order.setStatus(com.homeservice.entity.enums.OrderStatus.COMPLETED);
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> refundService.create(admin(), 1L, new RefundCreateRequest(100L, "售后")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(80002);
    }

    @Test
    @DisplayName("create：大额退款不再溢出为负数（refunded_fen 为 BIGINT）")
    void createShouldSupportLargeAmountWithoutOverflow() {
        ServiceOrder order = order(3_000_000_000L);
        OrderPayment payment = payment(4_000_000_000L, PaymentStatus.SUCCESS);
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(payment));
        when(refundRepository.save(any(OrderRefund.class))).thenAnswer(inv -> inv.getArgument(0));

        refundService.create(admin(), 1L, new RefundCreateRequest(500_000_000L, "大额退款"));

        assertThat(order.getRefundedFen()).isEqualTo(3_500_000_000L);
    }

    private AuthUser admin() {
        return new AuthUser(1L, "admin01", UserRole.ADMIN, "jti", Instant.now());
    }

    private ServiceOrder order(Long refundedFen) {
        ServiceOrder order = new ServiceOrder();
        order.setId(1L);
        order.setRefundedFen(refundedFen);
        return order;
    }

    private OrderPayment payment(Long amountFen, PaymentStatus status) {
        OrderPayment payment = new OrderPayment();
        payment.setId(9L);
        payment.setAmountFen(amountFen);
        payment.setStatus(status);
        payment.setChannel(com.homeservice.entity.enums.PaymentChannel.MOCK);
        return payment;
    }

    private OrderRefund refund() {
        OrderRefund refund = new OrderRefund();
        refund.setAmountFen(200L);
        refund.setReason("退款");
        refund.setStatus(com.homeservice.entity.enums.RefundStatus.SUCCESS);
        return refund;
    }
}
