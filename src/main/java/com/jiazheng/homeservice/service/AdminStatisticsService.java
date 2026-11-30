package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.AuditLog;
import com.jiazheng.homeservice.repository.AuditLogRepository;
import com.jiazheng.homeservice.repository.StaffApplicationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * 管理后台数据统计：仅聚合管理员权限范围内的入驻审核数据，不涉及用户端业务
 */
@Service
@Transactional(readOnly = true)
public class AdminStatisticsService {

    /** 审核状态分布条目：数量与占比（用于绘制条形宽度） */
    public record StatusShare(String label, long count, double percent) {
    }

    /** 月度审核处理条目：通过 / 驳回数量及相对最大值的百分比 */
    public record MonthlyReview(String label, long approved, long rejected, long total, double percent) {
    }

    private final StaffApplicationRepository applicationRepository;
    private final AuditLogRepository auditLogRepository;

    public AdminStatisticsService(StaffApplicationRepository applicationRepository,
                                  AuditLogRepository auditLogRepository) {
        this.applicationRepository = applicationRepository;
        this.auditLogRepository = auditLogRepository;
    }

    /** 入驻申请审核状态分布 */
    public List<StatusShare> reviewStatusDistribution() {
        long pending = applicationRepository.countByStatus(StaffApplicationService.STATUS_PENDING);
        long approved = applicationRepository.countByStatus(StaffApplicationService.STATUS_APPROVED);
        long rejected = applicationRepository.countByStatus(StaffApplicationService.STATUS_REJECTED);
        long total = pending + approved + rejected;
        return List.of(
                new StatusShare(StaffApplicationService.STATUS_PENDING, pending, percentage(pending, total)),
                new StatusShare(StaffApplicationService.STATUS_APPROVED, approved, percentage(approved, total)),
                new StatusShare(StaffApplicationService.STATUS_REJECTED, rejected, percentage(rejected, total))
        );
    }

    /** 近 6 个月审核处理量趋势（按审核操作时间统计通过 / 驳回次数） */
    public List<MonthlyReview> monthlyReviewTrend() {
        YearMonth current = YearMonth.now();
        List<YearMonth> months = IntStream.rangeClosed(0, 5)
                .mapToObj(i -> current.minusMonths(5 - i))
                .toList();

        Map<YearMonth, long[]> counts = new LinkedHashMap<>();
        months.forEach(month -> counts.put(month, new long[2]));

        LocalDateTime start = months.get(0).atDay(1).atStartOfDay();
        for (AuditLog log : auditLogRepository.findByCreatedAtGreaterThanEqualOrderByIdAsc(start)) {
            if (log.getCreatedAt() == null) {
                continue;
            }
            long[] target = counts.get(YearMonth.from(log.getCreatedAt()));
            if (target == null) {
                continue;
            }
            if ("审核通过".equals(log.getAction())) {
                target[0]++;
            } else if ("驳回申请".equals(log.getAction())) {
                target[1]++;
            }
        }

        long max = counts.values().stream()
                .mapToLong(value -> value[0] + value[1])
                .max()
                .orElse(0);

        List<MonthlyReview> items = new ArrayList<>();
        counts.forEach((month, value) -> {
            long total = value[0] + value[1];
            double percent = max == 0 ? 0 : total * 100.0 / max;
            items.add(new MonthlyReview(month.getMonthValue() + "月", value[0], value[1], total, percent));
        });
        return items;
    }

    /** 计算占比，分母为 0 时返回 0 */
    private double percentage(long value, long total) {
        return total == 0 ? 0 : value * 100.0 / total;
    }
}
