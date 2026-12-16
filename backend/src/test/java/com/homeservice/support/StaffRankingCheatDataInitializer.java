package com.homeservice.support;

import com.homeservice.entity.Evaluation;
import com.homeservice.entity.EvaluationReport;
import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffProfile;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ReportStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.EvaluationReportRepository;
import com.homeservice.repository.EvaluationRepository;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffProfileRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 防刷集成测试的数据构造器。
 *
 * <p>只在 {@code test} profile 生效；所有手机号、名称、订单号都带唯一后缀，
 * 配合测试类上的 {@code @Transactional} 在用例结束后回滚。</p>
 */
@Component
@Profile("test")
@RequiredArgsConstructor
public class StaffRankingCheatDataInitializer {

    private static final String RAW_PASSWORD = "Test@1234";
    private static final AtomicLong SEQUENCE = new AtomicLong();

    private final SysUserRepository userRepository;
    private final StaffRepository staffRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final ServiceItemRepository itemRepository;
    private final ServiceOrderRepository orderRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationReportRepository reportRepository;
    private final PasswordEncoder passwordEncoder;

    public SysUser createUser(String nickname, UserRole role, LocalDateTime createdAt) {
        SysUser user = new SysUser();
        user.setPhone(uniquePhone());
        user.setNickname(nickname + "-" + uniqueSuffix());
        user.setPassword(passwordEncoder.encode(RAW_PASSWORD));
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setSessionVersion(0L);
        user.setCreatedAt(createdAt);
        return userRepository.save(user);
    }

    public Staff createStaff(SysUser user, boolean qualificationVerified) {
        Staff staff = new Staff();
        staff.setUserId(user.getId());
        staff.setName("服务人员-" + uniqueSuffix());
        staff.setPhone(user.getPhone());
        staff.setServiceType("保洁清洗");
        staff.setRating(new BigDecimal("5.00"));
        staff.setServedCount(0);
        staff.setStatus(StaffStatus.IDLE);
        staff.setBlockedFlag(Boolean.FALSE);
        Staff saved = staffRepository.save(staff);

        StaffProfile profile = new StaffProfile();
        profile.setUserId(user.getId());
        profile.setIdentityVerified(Boolean.TRUE);
        profile.setQualificationVerified(qualificationVerified);
        staffProfileRepository.save(profile);
        return saved;
    }

    public ServiceCategory createCategory() {
        ServiceCategory category = new ServiceCategory();
        category.setName("防刷测试分类-" + uniqueSuffix());
        category.setSortOrder(0);
        category.setEnabled(true);
        return categoryRepository.save(category);
    }

    public ServiceItem createItem(Staff owner, ServiceCategory category, String name) {
        ServiceItem item = new ServiceItem();
        item.setCategoryId(category.getId());
        item.setName(name + "-" + uniqueSuffix());
        item.setSummary("防刷测试项目");
        item.setPriceFen(10000);
        item.setUnit("次");
        item.setDurationMinutes(60);
        item.setStatus(ServiceItemStatus.ON_SALE);
        item.setOwnerStaffId(owner == null ? null : owner.getId());
        item.setSalesCount(0);
        return itemRepository.save(item);
    }

    public ServiceOrder createCompletedOrder(SysUser customer, Staff staff, ServiceItem item,
                                             LocalDateTime completedAt) {
        ServiceOrder order = new ServiceOrder();
        order.setOrderNo("CHEAT-" + uniqueSuffix());
        order.setUserId(customer.getId());
        order.setItemId(item.getId());
        order.setStaffId(staff == null ? null : staff.getId());
        order.setContactName("测试客户");
        order.setContactPhone(customer.getPhone());
        order.setAddressText("防刷测试地址");
        order.setItemNameSnapshot(item.getName());
        order.setUnitPriceFen(item.getPriceFen());
        order.setQuantity(1);
        order.setTotalAmountFen((long) item.getPriceFen());
        order.setStatus(OrderStatus.COMPLETED);
        order.setServiceStartAt(completedAt.minusHours(2));
        order.setServiceEndAt(completedAt.minusHours(1));
        order.setCompletedAt(completedAt);
        order.setCancelFeeFen(0);
        order.setRefundedFen(0L);
        return orderRepository.save(order);
    }

    public Evaluation createEvaluation(ServiceOrder order, int rating) {
        Evaluation evaluation = new Evaluation();
        evaluation.setOrderId(order.getId());
        evaluation.setUserId(order.getUserId());
        evaluation.setStaffId(order.getStaffId());
        evaluation.setRating(rating);
        evaluation.setContent("防刷测试评价");
        evaluation.setAnonymous(Boolean.FALSE);
        return evaluationRepository.save(evaluation);
    }

    public EvaluationReport createValidReport(Evaluation evaluation, Staff staff, SysUser reporter) {
        EvaluationReport report = new EvaluationReport();
        report.setEvaluationId(evaluation.getId());
        report.setOrderId(evaluation.getOrderId());
        report.setStaffId(staff.getId());
        report.setReporterUserId(reporter.getId());
        report.setReason("防刷测试举报");
        report.setStatus(ReportStatus.VALID);
        report.setHandledAt(LocalDateTime.now());
        report.setHandleNote("测试标记成立");
        return reportRepository.save(report);
    }

    /**
     * 场景 1：两个账号互为客户与服务人员，各自发布项目并互相下单、互评五星。
     *
     * @param ordersPerSide 每个方向构造的完成订单数
     */
    public MutualOrderFixture buildMutualOrderScenario(int ordersPerSide) {
        LocalDateTime oldAccount = LocalDateTime.now().minusDays(30);
        SysUser userA = createUser("互刷A", UserRole.STAFF, oldAccount);
        SysUser userB = createUser("互刷B", UserRole.STAFF, oldAccount);
        Staff staffA = createStaff(userA, true);
        Staff staffB = createStaff(userB, true);
        ServiceCategory category = createCategory();
        ServiceItem itemA = createItem(staffA, category, "A的项目");
        ServiceItem itemB = createItem(staffB, category, "B的项目");

        LocalDateTime base = LocalDateTime.now().minusDays(3);
        for (int i = 0; i < ordersPerSide; i++) {
            ServiceOrder orderForA = createCompletedOrder(userB, staffA, itemA, base.plusMinutes(i * 10L));
            createEvaluation(orderForA, 5);
            ServiceOrder orderForB = createCompletedOrder(userA, staffB, itemB, base.plusMinutes(i * 10L + 5));
            createEvaluation(orderForB, 5);
        }
        return new MutualOrderFixture(userA, staffA, userB, staffB);
    }

    /**
     * 场景 2：服务人员发布自己的服务项目，用于验证自买自接拦截。
     */
    public SelfOrderFixture buildSelfOrderScenario() {
        SysUser staffUser = createUser("自买自接", UserRole.STAFF, LocalDateTime.now().minusDays(30));
        Staff staff = createStaff(staffUser, false);
        ServiceCategory category = createCategory();
        ServiceItem item = createItem(staff, category, "自己的项目");
        return new SelfOrderFixture(staffUser, staff, item);
    }

    /**
     * 场景 3：N 个注册 1 天的独立客户，各下 1 单并各给 1 条五星好评。
     *
     * <p>使用独立客户是为了避免「同一客户最多 3 单」规则，单独验证新客户半权规则。</p>
     */
    public NewCustomerReviewFixture buildNewCustomerReviewScenario(int reviewCount) {
        SysUser staffUser = createUser("新客测试人员", UserRole.STAFF, LocalDateTime.now().minusDays(30));
        Staff staff = createStaff(staffUser, false);
        ServiceCategory category = createCategory();
        ServiceItem item = createItem(staff, category, "服务项目");

        LocalDateTime newCustomerCreatedAt = LocalDateTime.now().minusDays(1);
        LocalDateTime completedAt = LocalDateTime.now().minusHours(1);
        for (int i = 0; i < reviewCount; i++) {
            SysUser customer = createUser("新客户" + i, UserRole.USER, newCustomerCreatedAt);
            ServiceOrder order = createCompletedOrder(customer, staff, item, completedAt.plusMinutes(i));
            createEvaluation(order, 5);
        }
        return new NewCustomerReviewFixture(staffUser, staff);
    }

    /**
     * 场景 4：同一客户完成 N 单并好评，随后这些评价被举报且全部核实成立。
     */
    public ReportFixture buildValidReportScenario(int reportCount) {
        LocalDateTime oldAccount = LocalDateTime.now().minusDays(30);
        SysUser staffUser = createUser("被举报人员", UserRole.STAFF, oldAccount);
        SysUser customer = createUser("举报测试客户", UserRole.USER, oldAccount);
        Staff staff = createStaff(staffUser, false);
        ServiceCategory category = createCategory();
        ServiceItem item = createItem(staff, category, "服务项目");

        LocalDateTime completedAt = LocalDateTime.now().minusHours(2);
        for (int i = 0; i < reportCount; i++) {
            ServiceOrder order = createCompletedOrder(customer, staff, item, completedAt.plusMinutes(i));
            Evaluation evaluation = createEvaluation(order, 5);
            createValidReport(evaluation, staff, staffUser);
        }
        return new ReportFixture(staffUser, staff);
    }

    /** 场景 1 数据：A/B 两个服务人员账号与档案。 */
    public record MutualOrderFixture(SysUser staffUserA, Staff staffA,
                                     SysUser staffUserB, Staff staffB) {
    }

    /** 场景 2 数据：服务人员、本人档案与本人项目。 */
    public record SelfOrderFixture(SysUser staffUser, Staff staff, ServiceItem item) {
    }

    /** 场景 3 数据：被评价的服务人员。 */
    public record NewCustomerReviewFixture(SysUser staffUser, Staff staff) {
    }

    /** 场景 4 数据：被举报的服务人员。 */
    public record ReportFixture(SysUser staffUser, Staff staff) {
    }

    private String uniqueSuffix() {
        return String.format("%08d",
                Math.floorMod(System.nanoTime() + SEQUENCE.incrementAndGet(), 100_000_000L));
    }

    private String uniquePhone() {
        return "1" + String.format("%010d",
                Math.floorMod(System.nanoTime() + SEQUENCE.incrementAndGet(), 10_000_000_000L));
    }
}
