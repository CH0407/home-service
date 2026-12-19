package com.homeservice.service;

import com.homeservice.dto.response.DashboardResponse;
import com.homeservice.dto.response.StatisticsOverviewResponse;
import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.AppointmentRepository;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatisticsServiceTest {

    @Mock
    private ServiceOrderRepository orderRepository;
    @Mock
    private ServiceItemRepository itemRepository;
    @Mock
    private StaffRepository staffRepository;
    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private ServiceCategoryRepository categoryRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private OrderPaymentRepository paymentRepository;

    @InjectMocks
    private StatisticsService statisticsService;

    @Test
    @DisplayName("overview：汇总订单、状态、分类、月度收入与热销项目")
    void overviewShouldAggregateAllMetrics() {
        when(orderRepository.count()).thenReturn(10L);
        when(orderRepository.countByStatus(OrderStatus.COMPLETED)).thenReturn(4L);
        when(paymentRepository.sumAmountForOrderStatus(
                com.homeservice.entity.enums.PaymentStatus.SUCCESS, OrderStatus.COMPLETED)).thenReturn(4500L);
        when(orderRepository.sumRefundedByStatus(OrderStatus.COMPLETED)).thenReturn(500L);
        when(paymentRepository.sumAmountForCompletedBetween(
                eq(com.homeservice.entity.enums.PaymentStatus.SUCCESS), eq(OrderStatus.COMPLETED),
                any(), any())).thenReturn(500L);
        when(orderRepository.sumRefundedBetween(eq(OrderStatus.COMPLETED), any(), any())).thenReturn(0L);

        ServiceOrderRepository.StatusCount doneCount = mock(ServiceOrderRepository.StatusCount.class);
        when(doneCount.getStatus()).thenReturn(OrderStatus.COMPLETED);
        when(doneCount.getTotal()).thenReturn(4L);
        when(orderRepository.countGroupByStatus()).thenReturn(List.of(doneCount));

        ServiceCategory category = new ServiceCategory();
        category.setId(1L);
        category.setName("保洁");
        when(categoryRepository.findAll()).thenReturn(List.of(category));

        ServiceItemRepository.CategoryCount categoryCount = mock(ServiceItemRepository.CategoryCount.class);
        when(categoryCount.getCategoryId()).thenReturn(1L);
        when(categoryCount.getTotal()).thenReturn(6L);
        when(itemRepository.countGroupByCategory()).thenReturn(List.of(categoryCount));

        ServiceItem item = new ServiceItem();
        item.setName("深度保洁");
        item.setSalesCount(null);
        when(itemRepository.findTop5ByOrderBySalesCountDesc()).thenReturn(List.of(item));

        StatisticsOverviewResponse response = statisticsService.overview();

        assertThat(response.orderCount()).isEqualTo(10L);
        assertThat(response.completedCount()).isEqualTo(4L);
        assertThat(response.revenueFen()).isEqualTo(4000L);
        assertThat(response.avgOrderFen()).isEqualTo(1000L);
        assertThat(response.completeRate()).isEqualTo(40);
        assertThat(response.statusDistribution()).hasSize(OrderStatus.values().length);
        assertThat(response.monthlyRevenue()).hasSize(6);
        assertThat(response.monthlyRevenue().get(0).amountFen()).isEqualTo(500L);
        assertThat(response.topItems()).singleElement()
                .satisfies(top -> assertThat(top.salesCount()).isZero());
        assertThat(response.categoryDistribution()).singleElement()
                .satisfies(c -> assertThat(c.category()).isEqualTo("保洁"));
    }

    @Test
    @DisplayName("overview：空数据不除零，null 金额按 0 处理")
    void overviewShouldHandleEmptyData() {
        when(orderRepository.count()).thenReturn(0L);
        when(orderRepository.countByStatus(OrderStatus.COMPLETED)).thenReturn(0L);
        when(paymentRepository.sumAmountForOrderStatus(
                com.homeservice.entity.enums.PaymentStatus.SUCCESS, OrderStatus.COMPLETED)).thenReturn(null);
        when(orderRepository.sumRefundedByStatus(OrderStatus.COMPLETED)).thenReturn(null);
        when(orderRepository.countGroupByStatus()).thenReturn(List.of());
        when(paymentRepository.sumAmountForCompletedBetween(
                eq(com.homeservice.entity.enums.PaymentStatus.SUCCESS), eq(OrderStatus.COMPLETED),
                any(), any())).thenReturn(null);
        when(orderRepository.sumRefundedBetween(eq(OrderStatus.COMPLETED), any(), any())).thenReturn(null);
        when(categoryRepository.findAll()).thenReturn(List.of());
        when(itemRepository.countGroupByCategory()).thenReturn(List.of());
        when(itemRepository.findTop5ByOrderBySalesCountDesc()).thenReturn(List.of());

        StatisticsOverviewResponse response = statisticsService.overview();

        assertThat(response.revenueFen()).isZero();
        assertThat(response.avgOrderFen()).isZero();
        assertThat(response.completeRate()).isZero();
    }

    @Test
    @DisplayName("dashboard：管理员统计全量预约与通知")
    void dashboardForAdmin() {
        when(orderRepository.findTop3ByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(appointmentRepository.findTop3ByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(appointmentRepository.count()).thenReturn(8L);
        when(itemRepository.count()).thenReturn(5L);
        when(staffRepository.count()).thenReturn(3L);
        when(orderRepository.count()).thenReturn(12L);
        when(paymentRepository.sumAmountForOrderStatus(
                com.homeservice.entity.enums.PaymentStatus.SUCCESS, OrderStatus.COMPLETED)).thenReturn(900L);
        when(orderRepository.sumRefundedByStatus(OrderStatus.COMPLETED)).thenReturn(0L);
        when(notificationService.recent(1L)).thenReturn(List.of());

        AuthUser admin = new AuthUser(1L, "admin01", UserRole.ADMIN, "jti", Instant.now().plusSeconds(60));
        DashboardResponse response = statisticsService.dashboard(admin);

        assertThat(response.itemCount()).isEqualTo(5L);
        assertThat(response.staffCount()).isEqualTo(3L);
        assertThat(response.orderCount()).isEqualTo(12L);
        assertThat(response.appointmentCount()).isEqualTo(8L);
        assertThat(response.revenueFen()).isEqualTo(900L);
    }

    @Test
    @DisplayName("dashboard：普通用户只看自己的订单、预约与统计")
    void dashboardForNormalUser() {
        when(orderRepository.findTop3ByUserIdOrderByCreatedAtDesc(9L)).thenReturn(List.of());
        when(orderRepository.countByUserId(9L)).thenReturn(4L);
        when(paymentRepository.sumAmountForUserOrderStatus(
                9L, com.homeservice.entity.enums.PaymentStatus.SUCCESS, OrderStatus.COMPLETED)).thenReturn(300L);
        when(orderRepository.sumRefundedByUserAndStatus(9L, OrderStatus.COMPLETED)).thenReturn(0L);
        when(appointmentRepository.findTop3ByUserIdOrderByCreatedAtDesc(9L)).thenReturn(List.of());
        when(appointmentRepository.countByUserId(9L)).thenReturn(2L);
        when(itemRepository.count()).thenReturn(5L);
        when(staffRepository.count()).thenReturn(3L);
        when(notificationService.recent(9L)).thenReturn(List.of());

        AuthUser user = new AuthUser(9L, "2024001", UserRole.USER, "jti", Instant.now().plusSeconds(60));
        DashboardResponse response = statisticsService.dashboard(user);

        assertThat(response.appointmentCount()).isEqualTo(2L);
        assertThat(response.orderCount()).isEqualTo(4L);
        assertThat(response.revenueFen()).isEqualTo(300L);
        assertThat(response.recentOrders()).isEmpty();
        verify(orderRepository).countByUserId(9L);
        verify(paymentRepository).sumAmountForUserOrderStatus(
                9L, com.homeservice.entity.enums.PaymentStatus.SUCCESS, OrderStatus.COMPLETED);
        verify(orderRepository, never()).count();
        verify(orderRepository, never()).sumRefundedByStatus(OrderStatus.COMPLETED);
    }
}
