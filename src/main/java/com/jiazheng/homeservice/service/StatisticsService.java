package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.repository.ServiceOrderRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * 数据统计业务层：订单状态分布、服务分类占比、月度金额趋势、热门项目排行
 */
@Service
@Transactional(readOnly = true)
public class StatisticsService {

    /** 图表条目的通用模型：标签、数量、占最大值的百分比（用于绘制条形宽度） */
    public record BarItem(String label, long count, double percent) {
    }

    /** 月度金额模型 */
    public record MonthlyRevenue(String label, BigDecimal amount, double percent) {
    }

    /** 排行条目模型 */
    public record TopItem(String name, long count, double percent) {
    }

    private final ServiceOrderRepository orderRepository;

    public StatisticsService(ServiceOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /** 订单总数 */
    public long orderCount() {
        return orderRepository.count();
    }

    /** 已完成订单数 */
    public long completedCount() {
        return orderRepository.countByStatus("已完成");
    }

    /** 有效订单总金额（不含已取消） */
    public BigDecimal totalRevenue() {
        BigDecimal revenue = orderRepository.sumRevenue();
        return revenue == null ? BigDecimal.ZERO : revenue;
    }

    /** 平均客单价（有效订单金额 / 有效订单数） */
    public BigDecimal averageOrderAmount() {
        long validOrders = orderRepository.countByStatusNot("已取消");
        if (validOrders == 0) {
            return BigDecimal.ZERO;
        }
        return totalRevenue().divide(BigDecimal.valueOf(validOrders), 2, RoundingMode.HALF_UP);
    }

    /** 订单完成率（%） */
    public double completionRate() {
        long total = orderCount();
        return total == 0 ? 0 : completedCount() * 100.0 / total;
    }

    /** 订单状态分布 */
    public List<BarItem> statusDistribution() {
        Map<String, Long> counts = new LinkedHashMap<>();
        ServiceOrderService.ORDER_STATUSES.forEach(status -> counts.put(status, 0L));
        for (Object[] row : orderRepository.countGroupByStatus()) {
            String status = String.valueOf(row[0]);
            counts.merge(status, ((Number) row[1]).longValue(), Long::sum);
        }
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        List<BarItem> items = new ArrayList<>();
        counts.forEach((label, count) -> items.add(new BarItem(label, count, percentage(count, total))));
        return items;
    }

    /** 服务分类订单占比 */
    public List<BarItem> categoryDistribution() {
        List<BarItem> items = new ArrayList<>();
        long total = 0;
        List<Object[]> rows = orderRepository.countGroupByCategory();
        for (Object[] row : rows) {
            total += ((Number) row[1]).longValue();
        }
        for (Object[] row : rows) {
            long count = ((Number) row[1]).longValue();
            items.add(new BarItem(String.valueOf(row[0]), count, percentage(count, total)));
        }
        return items;
    }

    /** 近 6 个月有效服务金额趋势 */
    public List<MonthlyRevenue> monthlyRevenue() {
        YearMonth current = YearMonth.now();
        List<YearMonth> months = IntStream.rangeClosed(0, 5)
                .mapToObj(i -> current.minusMonths(5 - i))
                .toList();
        LocalDateTime start = months.get(0).atDay(1).atStartOfDay();

        Map<String, BigDecimal> revenueMap = new LinkedHashMap<>();
        for (Object[] row : orderRepository.sumMonthlyRevenue(start)) {
            int year = ((Number) row[0]).intValue();
            int month = ((Number) row[1]).intValue();
            BigDecimal amount = row[2] == null ? BigDecimal.ZERO : (BigDecimal) row[2];
            revenueMap.put(year + "-" + month, amount);
        }

        BigDecimal max = BigDecimal.ZERO;
        for (YearMonth ym : months) {
            BigDecimal amount = revenueMap.getOrDefault(ym.getYear() + "-" + ym.getMonthValue(), BigDecimal.ZERO);
            if (amount.compareTo(max) > 0) {
                max = amount;
            }
        }

        List<MonthlyRevenue> items = new ArrayList<>();
        for (YearMonth ym : months) {
            BigDecimal amount = revenueMap.getOrDefault(ym.getYear() + "-" + ym.getMonthValue(), BigDecimal.ZERO);
            double percent = max.signum() == 0 ? 0
                    : amount.doubleValue() * 100.0 / max.doubleValue();
            items.add(new MonthlyRevenue(ym.getMonthValue() + "月", amount, percent));
        }
        return items;
    }

    /** 热门服务项目排行（前 5） */
    public List<TopItem> topItems() {
        List<Object[]> rows = orderRepository.findTopItemNames(PageRequest.of(0, 5));
        List<TopItem> items = new ArrayList<>();
        long max = rows.isEmpty() ? 0 : ((Number) rows.get(0)[1]).longValue();
        for (Object[] row : rows) {
            long count = ((Number) row[1]).longValue();
            items.add(new TopItem(String.valueOf(row[0]), count, percentage(count, max)));
        }
        return items;
    }

    /** 计算占比，分母为 0 时返回 0 */
    private double percentage(long value, long total) {
        return total == 0 ? 0 : value * 100.0 / total;
    }
}
