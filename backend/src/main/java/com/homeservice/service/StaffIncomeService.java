package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.response.StaffIncomeResponse;
import com.homeservice.dto.response.StaffIncomeSummary;
import com.homeservice.dto.request.StaffIncomePayoutRequest;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffIncomeRecord;
import com.homeservice.entity.enums.IncomeStatus;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ComplaintStatus;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.repository.ComplaintRepository;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffIncomeRecordRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 服务人员收入与结算。
 *
 * <p>订单完成后需经过 {@code settlement.hold_days} 天售后冻结期且无未结投诉，才会生成 PENDING 结算明细；
 * {@code settle_date} 记录生成结算明细的日期（冻结期满后的实际结算日），登记打款前再次校验无未结投诉。
 * 只生成结算明细，不做提现；出款渠道（微信商家转账）待接入后由 PENDING 流转到 SETTLED。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffIncomeService {

    private static final Logger log = LoggerFactory.getLogger(StaffIncomeService.class);

    private final StaffIncomeRecordRepository incomeRepository;
    private final ServiceOrderRepository orderRepository;
    private final StaffRepository staffRepository;
    private final PlatformConfigService configService;
    private final OrderPaymentRepository paymentRepository;
    private final ComplaintRepository complaintRepository;
    private final AuditLogService auditLogService;

    private static final Set<ComplaintStatus> OPEN_COMPLAINT_STATUSES =
            Set.of(ComplaintStatus.PENDING, ComplaintStatus.PROCESSING);

    /** 只结算支付成功、7 天售后冻结期已满且无未结投诉的订单。 */
    @Transactional(rollbackFor = Exception.class)
    public int settleEligibleOrders(LocalDate settlementDate) {
        LocalDate businessDate = settlementDate == null ? LocalDate.now() : settlementDate;
        LocalDateTime eligibleBefore = LocalDateTime.now().minusDays(configService.settlementHoldDays());
        List<ServiceOrder> orders = orderRepository
                .findByStatusAndCompletedAtBeforeOrderByCompletedAtAscIdAsc(
                        OrderStatus.COMPLETED, eligibleBefore);
        BigDecimal rate = configService.commissionRate();
        int created = 0;
        for (ServiceOrder order : orders) {
            if (order.getStaffId() == null || incomeRepository.existsByOrderId(order.getId())) {
                continue;
            }
            if (complaintRepository.existsByOrderIdAndStatusIn(order.getId(), OPEN_COMPLAINT_STATUSES)) {
                continue;
            }
            long paid = paidFen(order.getId());
            long refunded = order.getRefundedFen() == null ? 0L : order.getRefundedFen();
            long gross = Math.max(0L, paid - refunded);
            if (gross == 0L) {
                continue;
            }
            long commission = BigDecimal.valueOf(gross)
                    .multiply(rate)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
            commission = Math.min(commission, gross);

            StaffIncomeRecord record = new StaffIncomeRecord();
            record.setStaffId(order.getStaffId());
            record.setOrderId(order.getId());
            record.setOrderNo(order.getOrderNo());
            record.setGrossAmountFen(gross);
            record.setCommissionRate(rate);
            record.setCommissionFen(commission);
            record.setNetAmountFen(gross - commission);
            record.setSettleDate(businessDate);
            record.setStatus(IncomeStatus.PENDING);
            incomeRepository.save(record);
            created++;
        }
        if (created > 0) {
            log.info("[StaffIncome] {} 冻结期满结算：新增 {} 条，抽成比例 {}，冻结天数 {}",
                    businessDate, created, rate, configService.settlementHoldDays());
        }
        return created;
    }

    private long paidFen(Long orderId) {
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.SUCCESS)
                .mapToLong(payment -> payment.getAmountFen() == null ? 0L : payment.getAmountFen())
                .sum();
    }

    public PageResult<StaffIncomeResponse> list(Long staffId, IncomeStatus status, Integer page, Integer pageSize) {
        Page<StaffIncomeRecord> result = incomeRepository.search(staffId, status,
                PageSupport.of(page, pageSize, Sort.unsorted()));
        return PageResult.from(result, StaffIncomeResponse::from);
    }

    public PageResult<StaffIncomeResponse> listMine(AuthUser operator, Integer page, Integer pageSize) {
        Staff staff = staffRepository.findByUserId(operator.id())
                .orElseThrow(() -> new BizException(70001, "服务人员档案不存在", HttpStatus.NOT_FOUND));
        return list(staff.getId(), null, page, pageSize);
    }

    /** 管理员登记线下打款；只有已过冻结期且待打款的记录可以操作。 */
    @Transactional(rollbackFor = Exception.class)
    public StaffIncomeResponse markPaid(AuthUser operator, Long id, StaffIncomePayoutRequest request) {
        StaffIncomeRecord record = incomeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BizException(40400, "收入记录不存在", HttpStatus.NOT_FOUND));
        if (record.getStatus() != IncomeStatus.PENDING) {
            throw new BizException(170001, "当前收入状态不允许登记打款", HttpStatus.CONFLICT);
        }
        if (record.getSettleDate().isAfter(LocalDate.now())) {
            throw new BizException(170002, "收入仍在售后冻结期，不能登记打款", HttpStatus.CONFLICT);
        }
        // 结算后新增的未结投诉会暂停打款，待投诉处理完毕后再登记
        if (complaintRepository.existsByOrderIdAndStatusIn(record.getOrderId(), OPEN_COMPLAINT_STATUSES)) {
            throw new BizException(170002, "该订单仍有未结投诉，暂不能登记打款", HttpStatus.CONFLICT);
        }
        record.setStatus(IncomeStatus.SETTLED);
        record.setSettledAt(LocalDateTime.now());
        record.setPayoutMethod(request.payoutMethod().trim());
        record.setPayoutReference(request.payoutReference().trim());
        StaffIncomeRecord saved = incomeRepository.save(record);
        auditLogService.record(operator, "SETTLEMENT", "PAYOUT", "STAFF_INCOME", saved.getId(),
                "线下打款 " + saved.getNetAmountFen() + " 分，方式：" + saved.getPayoutMethod()
                        + "，流水：" + saved.getPayoutReference());
        return StaffIncomeResponse.from(saved);
    }

    /** 管理端汇总：按人员 / 结算日 / 状态统计订单金额、平台抽成、人员净收入与条数。 */
    public StaffIncomeSummary summary(Long staffId, LocalDate settleDate, IncomeStatus status) {
        Object[] row = incomeRepository.summarize(staffId, settleDate, status);
        Object[] values = row;
        if (row != null && row.length == 1 && row[0] instanceof Object[] nested) {
            values = nested;
        }
        if (values == null || values.length < 4) {
            return new StaffIncomeSummary(0L, 0L, 0L, 0L);
        }
        return new StaffIncomeSummary(toLong(values[0]), toLong(values[1]), toLong(values[2]), toLong(values[3]));
    }

    private long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
