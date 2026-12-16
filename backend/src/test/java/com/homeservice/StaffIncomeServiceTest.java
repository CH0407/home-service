package com.homeservice;

import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.StaffIncomeRecord;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffIncomeRecordRepository;
import com.homeservice.service.StaffIncomeService;
import com.homeservice.support.ServiceOrderMockDataInitializer;
import com.homeservice.support.ServiceOrderMockDataInitializer.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** T+1 结算：抽成 5%、结算日 = 完成日 + 1、重复执行不重复计费。 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class StaffIncomeServiceTest {

    @Autowired
    private StaffIncomeService incomeService;

    @Autowired
    private ServiceOrderRepository orderRepository;

    @Autowired
    private StaffIncomeRecordRepository incomeRepository;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    private Fixtures data;
    private LocalDate completionDate;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
        completionDate = LocalDate.now().minusDays(1);
    }

    @Test
    @DisplayName("已完成订单生成结算明细：抽成 5%，结算日为完成日 + 1")
    void settleShouldSplitCommission() {
        createCompletedOrder(10000L, completionDate.atTime(10, 0));
        createCompletedOrder(20000L, completionDate.atTime(15, 0));

        int created = incomeService.settleCompletedOrders(completionDate);

        assertThat(created).isEqualTo(2);
        // 共享测试库中可能有开发种子数据的结算记录，只断言本次夹具人员的数据
        List<StaffIncomeRecord> records = incomeRepository.findAll().stream()
                .filter(record -> data.staff1().getId().equals(record.getStaffId()))
                .toList();
        assertThat(records).hasSize(2);
        StaffIncomeRecord first = records.stream()
                .filter(record -> record.getGrossAmountFen() == 10000L).findFirst().orElseThrow();
        assertThat(first.getCommissionRate()).isEqualByComparingTo(new BigDecimal("0.05"));
        assertThat(first.getCommissionFen()).isEqualTo(500L);
        assertThat(first.getNetAmountFen()).isEqualTo(9500L);
        assertThat(first.getSettleDate()).isEqualTo(completionDate.plusDays(1));
    }

    @Test
    @DisplayName("重复执行结算任务不重复计费")
    void settleIsIdempotent() {
        createCompletedOrder(10000L, completionDate.atTime(10, 0));

        assertThat(incomeService.settleCompletedOrders(completionDate)).isEqualTo(1);
        assertThat(incomeService.settleCompletedOrders(completionDate)).isZero();
        assertThat(incomeRepository.findAll().stream()
                .filter(record -> data.staff1().getId().equals(record.getStaffId()))
                .count()).isEqualTo(1);
    }

    @Test
    @DisplayName("未指派服务人员的订单不生成结算明细")
    void orderWithoutStaffSkipped() {
        ServiceOrder order = buildOrder(10000L, completionDate.atTime(10, 0));
        order.setStaffId(null);
        orderRepository.save(order);

        assertThat(incomeService.settleCompletedOrders(completionDate)).isZero();
    }

    @Test
    @DisplayName("结算汇总：金额、抽成、净收入与条数一致")
    void summaryShouldAggregate() {
        createCompletedOrder(10000L, completionDate.atTime(10, 0));
        createCompletedOrder(20000L, completionDate.atTime(15, 0));
        incomeService.settleCompletedOrders(completionDate);

        var summary = incomeService.summary(data.staff1().getId(), completionDate.plusDays(1), null);

        assertThat(summary.grossTotalFen()).isEqualTo(30000L);
        assertThat(summary.commissionTotalFen()).isEqualTo(1500L);
        assertThat(summary.netTotalFen()).isEqualTo(28500L);
        assertThat(summary.recordCount()).isEqualTo(2L);
    }

    private void createCompletedOrder(long amountFen, LocalDateTime completedAt) {
        orderRepository.save(buildOrder(amountFen, completedAt));
    }

    /** 构造已完成订单（不落库，由调用方决定是否保存）。 */
    private ServiceOrder buildOrder(long amountFen, LocalDateTime completedAt) {
        ServiceOrder order = new ServiceOrder();
        order.setOrderNo("INCOME-" + System.nanoTime());
        order.setUserId(data.customer1().getId());
        order.setItemId(data.onSale().getId());
        order.setStaffId(data.staff1().getId());
        order.setContactName("结算客户");
        order.setContactPhone("13800002222");
        order.setAddressText("结算测试地址");
        order.setItemNameSnapshot(data.onSale().getName());
        order.setUnitPriceFen((int) amountFen);
        order.setQuantity(1);
        order.setTotalAmountFen(amountFen);
        order.setStatus(OrderStatus.COMPLETED);
        order.setServiceStartAt(completedAt.minusHours(2));
        order.setServiceEndAt(completedAt);
        order.setCompletedAt(completedAt);
        order.setCancelFeeFen(0);
        order.setRefundedFen(0L);
        return order;
    }
}
