package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.response.StaffIncomeResponse;
import com.homeservice.dto.response.StaffIncomeSummary;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffIncomeRecord;
import com.homeservice.entity.enums.IncomeStatus;
import com.homeservice.entity.enums.OrderStatus;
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

/**
 * 服务人员收入与 T+1 结算。
 *
 * <p>只生成结算明细，不做提现；出款渠道（微信商家转账）待接入后由 PENDING 流转到 SETTLED。</p>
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

    /**
     * 结算指定“完成日期”的已完成订单：抽成按当前配置快照，结算日 = 完成日 + 1 天。
     *
     * @return 本次新增的结算明细条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int settleCompletedOrders(LocalDate completionDate) {
        LocalDate businessDate = completionDate == null ? LocalDate.now().minusDays(1) : completionDate;
        LocalDateTime from = businessDate.atStartOfDay();
        LocalDateTime to = from.plusDays(1);
        List<ServiceOrder> orders = orderRepository
                .findByStatusAndCompletedAtGreaterThanEqualAndCompletedAtBefore(OrderStatus.COMPLETED, from, to);
        BigDecimal rate = configService.commissionRate();
        int created = 0;
        for (ServiceOrder order : orders) {
            if (order.getStaffId() == null || incomeRepository.existsByOrderId(order.getId())) {
                continue;
            }
            long gross = order.getTotalAmountFen() == null ? 0L : order.getTotalAmountFen();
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
            record.setSettleDate(businessDate.plusDays(1));
            record.setStatus(IncomeStatus.PENDING);
            incomeRepository.save(record);
            created++;
        }
        if (created > 0) {
            log.info("[StaffIncome] {} 完成订单结算：新增 {} 条，抽成比例 {}", businessDate, created, rate);
        }
        return created;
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
