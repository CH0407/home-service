package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.entity.Evaluation;
import com.homeservice.entity.EvaluationReport;
import com.homeservice.entity.RankingConfig;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffProfile;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.CompensationType;
import com.homeservice.entity.enums.ComplaintStatus;
import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ReportStatus;
import com.homeservice.repository.ComplaintRepository;
import com.homeservice.repository.EvaluationReportRepository;
import com.homeservice.repository.EvaluationRepository;
import com.homeservice.repository.RankingConfigRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffProfileRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.service.StaffScoreCalculator.StaffStats;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 服务人员评分统计：为 {@link StaffScoreCalculator} 汇总 {@link StaffStats}。
 *
 * <p>数据来源与口径：</p>
 * <ul>
 *   <li>成交：{@code service_order.status = COMPLETED} 的订单；</li>
 *   <li>取消：仅统计由服务人员发起（{@code cancelled_by = STAFF}）的 CANCELLED / REJECTED 订单，
 *       系统超时、客户主动取消不计入服务人员责任；</li>
 *   <li>评分：评价表 {@code evaluation} 中对应成交订单的评分；</li>
 *   <li>举报：{@code evaluation_report} 中管理员标记成立（VALID）的记录，
 *       以及认定服务人员有责并给予补偿的已结投诉；</li>
 *   <li>资质：{@code staff_profiles.qualification_verified}，已核验记 100 分。</li>
 * </ul>
 *
 * <p>防刷规则（逐条实现）：</p>
 * <ol>
 *   <li>同一对「客户—服务人员」只统计最早的 3 个已完成订单及其评价；</li>
 *   <li>客户在评价时注册不满 7 天的，评价按 0.5 权重计入（reviewSum 与 reviewCount 各乘 0.5）；</li>
 *   <li>举报成立所对应的评价不计入统计。</li>
 * </ol>
 *
 * <p>说明：{@code service_item} 不参与当前指标计算——成交、取消、评分都直接由订单与评价决定，
 * 项目仅用于订单展示与金额快照，因此这里不额外关联，避免无意义查询。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffStatsService {

    /** 防刷参数默认值：可被 ranking_config 中同名键覆盖。 */
    private static final int DEFAULT_MAX_ORDERS_PER_CUSTOMER = 3;
    private static final int DEFAULT_NEW_CUSTOMER_DAYS = 7;
    private static final double DEFAULT_NEW_CUSTOMER_WEIGHT = 0.5;

    private final StaffRepository staffRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ServiceOrderRepository orderRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationReportRepository reportRepository;
    private final ComplaintRepository complaintRepository;
    private final SysUserRepository userRepository;
    private final RankingConfigRepository configRepository;

    /** 按服务人员账号汇总统计。 */
    public StaffStats collect(Long userId) {
        Staff staff = staffRepository.findByUserId(userId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
        return collect(staff);
    }

    /** 按服务人员档案 ID 汇总统计。 */
    public StaffStats collectByStaffId(Long staffId) {
        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
        return collect(staff);
    }

    private StaffStats collect(Staff staff) {
        AntiCheatConfig antiCheat = loadAntiCheatConfig();
        List<ServiceOrder> countedOrders = countableCompletedOrders(staff.getId(), antiCheat.maxOrdersPerCustomer());
        // 只把服务人员主动拒单/取消归责到本人；系统超时、客户取消不计入
        int cancelledOrders = (int) (orderRepository.countByStaffIdAndStatusAndCancelledBy(
                staff.getId(), OrderStatus.CANCELLED, OperatorType.STAFF)
                + orderRepository.countByStaffIdAndStatusAndCancelledBy(
                staff.getId(), OrderStatus.REJECTED, OperatorType.STAFF));

        Set<Long> excludedEvaluationIds = validReportedEvaluationIds(staff.getId());
        double[] rating = weightedRating(countedOrders, excludedEvaluationIds, antiCheat);

        int reportCount = (int) reportRepository.countByStaffIdAndStatus(staff.getId(), ReportStatus.VALID);
        reportCount += (int) complaintRepository.countByStaffIdAndStatusInAndCompensationTypeNot(
                staff.getId(), Set.of(ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED), CompensationType.NONE);
        double qualificationScore = qualificationScore(staff.getUserId());

        return new StaffStats(countedOrders.size(), cancelledOrders,
                rating[1], rating[0], qualificationScore, reportCount);
    }

    /** 防刷规则 1：同一客户只保留最早的 maxOrdersPerCustomer 个已完成订单。 */
    private List<ServiceOrder> countableCompletedOrders(Long staffId, int maxOrdersPerCustomer) {
        List<ServiceOrder> completed = orderRepository.findByStaffIdAndStatusOrderByCompletedAtAscIdAsc(
                staffId, OrderStatus.COMPLETED);
        Map<Long, Integer> perCustomer = new HashMap<>();
        List<ServiceOrder> counted = new ArrayList<>();
        for (ServiceOrder order : completed) {
            int seen = perCustomer.merge(order.getUserId(), 1, Integer::sum);
            if (seen <= maxOrdersPerCustomer) {
                counted.add(order);
            }
        }
        return counted;
    }

    /** 读取防刷参数，缺失或非法时回退默认值。 */
    private AntiCheatConfig loadAntiCheatConfig() {
        int maxOrders = DEFAULT_MAX_ORDERS_PER_CUSTOMER;
        int newCustomerDays = DEFAULT_NEW_CUSTOMER_DAYS;
        double newCustomerWeight = DEFAULT_NEW_CUSTOMER_WEIGHT;
        for (RankingConfig config : configRepository.findAll()) {
            String key = config.getConfigKey();
            String value = config.getConfigValue();
            if (value == null || value.isBlank()) {
                continue;
            }
            try {
                switch (key) {
                    case "max_orders_per_customer" -> maxOrders = Math.max(1, Integer.parseInt(value.trim()));
                    case "new_customer_days" -> newCustomerDays = Math.max(0, Integer.parseInt(value.trim()));
                    case "new_customer_weight" -> newCustomerWeight = clampWeight(Double.parseDouble(value.trim()));
                    default -> {
                        // 其他参数与本服务无关
                    }
                }
            } catch (NumberFormatException ignored) {
                // 非法值回退默认值
            }
        }
        return new AntiCheatConfig(maxOrders, newCustomerDays, newCustomerWeight);
    }

    private double clampWeight(double value) {
        if (!Double.isFinite(value) || value < 0) {
            return 0;
        }
        return Math.min(1, value);
    }

    private record AntiCheatConfig(int maxOrdersPerCustomer, int newCustomerDays, double newCustomerWeight) {
    }

    /** 防刷规则 3：举报成立的评价从统计中剔除。 */
    private Set<Long> validReportedEvaluationIds(Long staffId) {
        List<EvaluationReport> validReports = reportRepository.findByStaffIdAndStatus(staffId, ReportStatus.VALID);
        Set<Long> ids = new HashSet<>();
        for (EvaluationReport report : validReports) {
            ids.add(report.getEvaluationId());
        }
        return ids;
    }

    /**
     * 汇总评价加权和与权重个数。
     *
     * @return 数组 [ratingSum, reviewCount]
     */
    private double[] weightedRating(List<ServiceOrder> countedOrders, Set<Long> excludedEvaluationIds,
                                    AntiCheatConfig antiCheat) {
        if (countedOrders.isEmpty()) {
            return new double[]{0, 0};
        }
        List<Long> orderIds = countedOrders.stream().map(ServiceOrder::getId).toList();
        List<Evaluation> evaluations = evaluationRepository.findByOrderIdIn(orderIds);
        if (evaluations.isEmpty()) {
            return new double[]{0, 0};
        }

        Set<Long> customerIds = new HashSet<>();
        for (Evaluation evaluation : evaluations) {
            customerIds.add(evaluation.getUserId());
        }
        Map<Long, SysUser> customers = new HashMap<>();
        for (SysUser user : userRepository.findAllById(customerIds)) {
            customers.put(user.getId(), user);
        }

        double ratingSum = 0;
        double reviewCount = 0;
        for (Evaluation evaluation : evaluations) {
            if (excludedEvaluationIds.contains(evaluation.getId())) {
                continue;
            }
            double weight = evaluationWeight(customers.get(evaluation.getUserId()), evaluation.getCreatedAt(), antiCheat);
            ratingSum += weight * evaluation.getRating();
            reviewCount += weight;
        }
        return new double[]{ratingSum, reviewCount};
    }

    /** 防刷规则 2：评价时客户注册不足 newCustomerDays 天，按 newCustomerWeight 计入。 */
    private double evaluationWeight(SysUser customer, LocalDateTime evaluatedAt, AntiCheatConfig antiCheat) {
        if (customer == null || customer.getCreatedAt() == null || evaluatedAt == null) {
            return 1.0;
        }
        long registeredDays = Duration.between(customer.getCreatedAt(), evaluatedAt).toDays();
        return registeredDays < antiCheat.newCustomerDays() ? antiCheat.newCustomerWeight() : 1.0;
    }

    /** 资质分：已核验记 100，未核验记 0（docs/10 的证书分级待证书表落地后再细化）。 */
    private double qualificationScore(Long userId) {
        StaffProfile profile = staffProfileRepository.findByUserId(userId).orElse(null);
        if (profile == null) {
            return 0;
        }
        return Boolean.TRUE.equals(profile.getQualificationVerified()) ? 100 : 0;
    }
}
