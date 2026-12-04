package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.entity.Evaluation;
import com.homeservice.entity.EvaluationReport;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffProfile;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ReportStatus;
import com.homeservice.repository.EvaluationReportRepository;
import com.homeservice.repository.EvaluationRepository;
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
 *   <li>取消：{@code service_order.status = CANCELLED} 的订单；</li>
 *   <li>评分：评价表 {@code evaluation} 中对应成交订单的评分；</li>
 *   <li>举报：{@code evaluation_report} 中管理员标记成立（VALID）的记录；</li>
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

    /** 同一客户对同一服务人员最多计入的完成订单数。 */
    private static final int MAX_ORDERS_PER_CUSTOMER = 3;
    /** 新客户判定天数：注册不足该天数时评价按半权计入。 */
    private static final int NEW_CUSTOMER_DAYS = 7;
    /** 新客户评价权重。 */
    private static final double NEW_CUSTOMER_WEIGHT = 0.5;

    private final StaffRepository staffRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ServiceOrderRepository orderRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationReportRepository reportRepository;
    private final SysUserRepository userRepository;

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
        List<ServiceOrder> countedOrders = countableCompletedOrders(staff.getId());
        int cancelledOrders = (int) orderRepository.countByStaffIdAndStatus(staff.getId(), OrderStatus.CANCELLED);

        Set<Long> excludedEvaluationIds = validReportedEvaluationIds(staff.getId());
        double[] rating = weightedRating(countedOrders, excludedEvaluationIds);

        int reportCount = (int) reportRepository.countByStaffIdAndStatus(staff.getId(), ReportStatus.VALID);
        double qualificationScore = qualificationScore(staff.getUserId());

        return new StaffStats(countedOrders.size(), cancelledOrders,
                rating[1], rating[0], qualificationScore, reportCount);
    }

    /** 防刷规则 1：同一客户只保留最早的 3 个已完成订单。 */
    private List<ServiceOrder> countableCompletedOrders(Long staffId) {
        List<ServiceOrder> completed = orderRepository.findByStaffIdAndStatusOrderByCompletedAtAscIdAsc(
                staffId, OrderStatus.COMPLETED);
        Map<Long, Integer> perCustomer = new HashMap<>();
        List<ServiceOrder> counted = new ArrayList<>();
        for (ServiceOrder order : completed) {
            int seen = perCustomer.merge(order.getUserId(), 1, Integer::sum);
            if (seen <= MAX_ORDERS_PER_CUSTOMER) {
                counted.add(order);
            }
        }
        return counted;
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
    private double[] weightedRating(List<ServiceOrder> countedOrders, Set<Long> excludedEvaluationIds) {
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
            double weight = evaluationWeight(customers.get(evaluation.getUserId()), evaluation.getCreatedAt());
            ratingSum += weight * evaluation.getRating();
            reviewCount += weight;
        }
        return new double[]{ratingSum, reviewCount};
    }

    /** 防刷规则 2：评价时客户注册不足 7 天，按半权计入。 */
    private double evaluationWeight(SysUser customer, LocalDateTime evaluatedAt) {
        if (customer == null || customer.getCreatedAt() == null || evaluatedAt == null) {
            return 1.0;
        }
        long registeredDays = Duration.between(customer.getCreatedAt(), evaluatedAt).toDays();
        return registeredDays < NEW_CUSTOMER_DAYS ? NEW_CUSTOMER_WEIGHT : 1.0;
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
