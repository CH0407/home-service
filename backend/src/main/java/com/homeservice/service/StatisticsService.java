package com.homeservice.service;

import com.homeservice.dto.response.AppointmentResponse;
import com.homeservice.dto.response.DashboardResponse;
import com.homeservice.dto.response.OrderResponse;
import com.homeservice.dto.response.StatisticsOverviewResponse;
import com.homeservice.dto.response.StatisticsOverviewResponse.CategoryCount;
import com.homeservice.dto.response.StatisticsOverviewResponse.MonthlyRevenue;
import com.homeservice.dto.response.StatisticsOverviewResponse.StatusCount;
import com.homeservice.dto.response.StatisticsOverviewResponse.TopItem;
import com.homeservice.entity.Appointment;
import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.AppointmentRepository;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 数据统计与工作台。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticsService {

    private final ServiceOrderRepository orderRepository;
    private final ServiceItemRepository itemRepository;
    private final StaffRepository staffRepository;
    private final AppointmentRepository appointmentRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final NotificationService notificationService;
    private final OrderPaymentRepository paymentRepository;

    public StatisticsOverviewResponse overview() {
        long orderCount = orderRepository.count();
        long completedCount = orderRepository.countByStatus(OrderStatus.COMPLETED);
        long revenueFen = paidRevenueForStatus(OrderStatus.COMPLETED);
        long avgOrderFen = completedCount == 0 ? 0 : revenueFen / completedCount;
        int completeRate = orderCount == 0 ? 0 : (int) Math.round(completedCount * 100.0 / orderCount);

        Map<OrderStatus, Long> statusMap = orderRepository.countGroupByStatus().stream()
                .collect(Collectors.toMap(ServiceOrderRepository.StatusCount::getStatus,
                        ServiceOrderRepository.StatusCount::getTotal, (left, right) -> left));
        List<StatusCount> statusDistribution = Arrays.stream(OrderStatus.values())
                .map(status -> new StatusCount(status, statusMap.getOrDefault(status, 0L)))
                .toList();

        Map<Long, String> categoryNames = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName,
                        (left, right) -> left));
        List<CategoryCount> categoryDistribution = itemRepository.countGroupByCategory().stream()
                .map(count -> new CategoryCount(
                        categoryNames.getOrDefault(count.getCategoryId(), "未分类"), count.getTotal()))
                .toList();

        YearMonth current = YearMonth.now();
        List<MonthlyRevenue> monthlyRevenue = new ArrayList<>(6);
        for (int i = 5; i >= 0; i--) {
            YearMonth month = current.minusMonths(i);
            LocalDateTime start = month.atDay(1).atStartOfDay();
            LocalDateTime end = start.plusMonths(1);
            long paid = nullToZero(paymentRepository.sumAmountForCompletedBetween(
                    PaymentStatus.SUCCESS, OrderStatus.COMPLETED, start, end));
            long refunded = nullToZero(orderRepository.sumRefundedBetween(
                    OrderStatus.COMPLETED, start, end));
            long amount = Math.max(0L, paid - refunded);
            monthlyRevenue.add(new MonthlyRevenue(month.toString(), amount));
        }

        List<TopItem> topItems = itemRepository.findTop5ByOrderBySalesCountDesc().stream()
                .map(item -> new TopItem(item.getName(), item.getSalesCount() == null ? 0 : item.getSalesCount()))
                .toList();

        return new StatisticsOverviewResponse(orderCount, completedCount, revenueFen, avgOrderFen, completeRate,
                statusDistribution, categoryDistribution, monthlyRevenue, topItems);
    }

    public DashboardResponse dashboard(AuthUser user) {
        boolean admin = isAdmin(user);
        // 非管理员只能看到自己的订单与统计，避免返回他人联系方式、地址
        List<ServiceOrder> recent = admin
                ? orderRepository.findTop3ByOrderByCreatedAtDesc()
                : orderRepository.findTop3ByUserIdOrderByCreatedAtDesc(user.id());
        Set<Long> staffIds = recent.stream()
                .map(ServiceOrder::getStaffId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> staffNames = staffIds.isEmpty()
                ? Map.of()
                : staffRepository.findAllById(staffIds).stream()
                        .collect(Collectors.toMap(Staff::getId, Staff::getName, (left, right) -> left));
        List<OrderResponse> recentOrders = recent.stream()
                .map(order -> {
                    OrderPayment paid = paymentRepository
                            .findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                            .filter(payment -> payment.getStatus() == PaymentStatus.SUCCESS)
                            .findFirst().orElse(null);
                    return OrderResponse.from(order,
                            order.getStaffId() == null ? null : staffNames.get(order.getStaffId()),
                            paid != null, paid == null ? null : paid.getChannel());
                })
                .toList();

        List<Appointment> appointmentEntities = admin
                ? appointmentRepository.findTop3ByOrderByCreatedAtDesc()
                : appointmentRepository.findTop3ByUserIdOrderByCreatedAtDesc(user.id());
        List<AppointmentResponse> recentAppointments = appointmentEntities.stream()
                .map(AppointmentResponse::from)
                .toList();
        long appointmentCount = admin ? appointmentRepository.count() : appointmentRepository.countByUserId(user.id());
        long orderCount = admin ? orderRepository.count() : orderRepository.countByUserId(user.id());
        long revenueFen = admin
                ? paidRevenueForStatus(OrderStatus.COMPLETED)
                : paidRevenueForUser(user.id(), OrderStatus.COMPLETED);

        return new DashboardResponse(
                itemRepository.count(),
                staffRepository.count(),
                orderCount,
                appointmentCount,
                revenueFen,
                recentOrders,
                recentAppointments,
                notificationService.recent(user.id()));
    }

    private boolean isAdmin(AuthUser user) {
        return user.role() == UserRole.ADMIN || user.role() == UserRole.SUPER_ADMIN;
    }

    private long nullToZero(Long value) {
        return value == null ? 0L : value;
    }

    /** 只有真实成功的支付减去已退款金额才计为营收，订单应付金额本身不是收入。 */
    private long paidRevenueForStatus(OrderStatus status) {
        long paid = nullToZero(paymentRepository.sumAmountForOrderStatus(PaymentStatus.SUCCESS, status));
        long refunded = nullToZero(orderRepository.sumRefundedByStatus(status));
        return Math.max(0L, paid - refunded);
    }

    private long paidRevenueForUser(Long userId, OrderStatus status) {
        long paid = nullToZero(paymentRepository.sumAmountForUserOrderStatus(
                userId, PaymentStatus.SUCCESS, status));
        long refunded = nullToZero(orderRepository.sumRefundedByUserAndStatus(userId, status));
        return Math.max(0L, paid - refunded);
    }
}
