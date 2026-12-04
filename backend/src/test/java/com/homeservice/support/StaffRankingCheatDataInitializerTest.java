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
import com.homeservice.support.StaffRankingCheatDataInitializer.MutualOrderFixture;
import com.homeservice.support.StaffRankingCheatDataInitializer.NewCustomerReviewFixture;
import com.homeservice.support.StaffRankingCheatDataInitializer.ReportFixture;
import com.homeservice.support.StaffRankingCheatDataInitializer.SelfOrderFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 防刷测试数据构造器的单元测试。
 *
 * <p>用内存列表替身验证各构造方法的字段映射与场景数据量，不依赖 MySQL 与 Spring 上下文。</p>
 */
class StaffRankingCheatDataInitializerTest {

    private static final String HASH = "$2a$10$testhash";

    private final AtomicLong sequence = new AtomicLong();
    private final List<SysUser> users = new ArrayList<>();
    private final List<Staff> staffs = new ArrayList<>();
    private final List<StaffProfile> profiles = new ArrayList<>();
    private final List<ServiceCategory> categories = new ArrayList<>();
    private final List<ServiceItem> items = new ArrayList<>();
    private final List<ServiceOrder> orders = new ArrayList<>();
    private final List<Evaluation> evaluations = new ArrayList<>();
    private final List<EvaluationReport> reports = new ArrayList<>();

    private StaffRankingCheatDataInitializer initializer;

    @BeforeEach
    void setUp() {
        users.clear();
        staffs.clear();
        profiles.clear();
        categories.clear();
        items.clear();
        orders.clear();
        evaluations.clear();
        reports.clear();

        SysUserRepository userRepository = mock(SysUserRepository.class);
        StaffRepository staffRepository = mock(StaffRepository.class);
        StaffProfileRepository staffProfileRepository = mock(StaffProfileRepository.class);
        ServiceCategoryRepository categoryRepository = mock(ServiceCategoryRepository.class);
        ServiceItemRepository itemRepository = mock(ServiceItemRepository.class);
        ServiceOrderRepository orderRepository = mock(ServiceOrderRepository.class);
        EvaluationRepository evaluationRepository = mock(EvaluationRepository.class);
        EvaluationReportRepository reportRepository = mock(EvaluationReportRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

        when(passwordEncoder.encode(anyString())).thenReturn(HASH);
        when(userRepository.save(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            if (user.getId() == null) {
                user.setId(sequence.incrementAndGet());
            }
            users.add(user);
            return user;
        });
        when(staffRepository.save(any(Staff.class))).thenAnswer(invocation -> {
            Staff staff = invocation.getArgument(0);
            if (staff.getId() == null) {
                staff.setId(sequence.incrementAndGet());
            }
            staffs.add(staff);
            return staff;
        });
        when(staffProfileRepository.save(any(StaffProfile.class))).thenAnswer(invocation -> {
            StaffProfile profile = invocation.getArgument(0);
            if (profile.getId() == null) {
                profile.setId(sequence.incrementAndGet());
            }
            profiles.add(profile);
            return profile;
        });
        when(categoryRepository.save(any(ServiceCategory.class))).thenAnswer(invocation -> {
            ServiceCategory category = invocation.getArgument(0);
            if (category.getId() == null) {
                category.setId(sequence.incrementAndGet());
            }
            categories.add(category);
            return category;
        });
        when(itemRepository.save(any(ServiceItem.class))).thenAnswer(invocation -> {
            ServiceItem item = invocation.getArgument(0);
            if (item.getId() == null) {
                item.setId(sequence.incrementAndGet());
            }
            items.add(item);
            return item;
        });
        when(orderRepository.save(any(ServiceOrder.class))).thenAnswer(invocation -> {
            ServiceOrder order = invocation.getArgument(0);
            if (order.getId() == null) {
                order.setId(sequence.incrementAndGet());
            }
            orders.add(order);
            return order;
        });
        when(evaluationRepository.save(any(Evaluation.class))).thenAnswer(invocation -> {
            Evaluation evaluation = invocation.getArgument(0);
            if (evaluation.getId() == null) {
                evaluation.setId(sequence.incrementAndGet());
            }
            evaluations.add(evaluation);
            return evaluation;
        });
        when(reportRepository.save(any(EvaluationReport.class))).thenAnswer(invocation -> {
            EvaluationReport report = invocation.getArgument(0);
            if (report.getId() == null) {
                report.setId(sequence.incrementAndGet());
            }
            reports.add(report);
            return report;
        });

        initializer = new StaffRankingCheatDataInitializer(userRepository, staffRepository,
                staffProfileRepository, categoryRepository, itemRepository, orderRepository,
                evaluationRepository, reportRepository, passwordEncoder);
    }

    @Test
    @DisplayName("createUser：生成 11 位手机号、加密密码、角色与注册时间正确")
    void createUser_shouldFillAccountFields() {
        LocalDateTime createdAt = LocalDateTime.now().minusDays(30);

        SysUser user = initializer.createUser("测试用户", UserRole.STAFF, createdAt);

        assertThat(user.getId()).isNotNull();
        assertThat(user.getPhone()).matches("1\\d{10}");
        assertThat(user.getNickname()).startsWith("测试用户-");
        assertThat(user.getRole()).isEqualTo(UserRole.STAFF);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getSessionVersion()).isZero();
        assertThat(user.getPassword()).isEqualTo(HASH);
        assertThat(user.getCreatedAt()).isEqualTo(createdAt);
        assertThat(users).hasSize(1);
    }

    @Test
    @DisplayName("createStaff：生成可接单人员档案与认证信息")
    void createStaff_shouldCreateProfile() {
        SysUser user = initializer.createUser("服务人员", UserRole.STAFF, LocalDateTime.now().minusDays(30));

        Staff staff = initializer.createStaff(user, true);

        assertThat(staff.getUserId()).isEqualTo(user.getId());
        assertThat(staff.getPhone()).isEqualTo(user.getPhone());
        assertThat(staff.getStatus()).isEqualTo(StaffStatus.IDLE);
        assertThat(staff.getBlockedFlag()).isFalse();
        assertThat(staff.getServedCount()).isZero();
        assertThat(staff.getRating()).isEqualByComparingTo("5.00");
        assertThat(profiles).hasSize(1);
        StaffProfile profile = profiles.get(0);
        assertThat(profile.getUserId()).isEqualTo(user.getId());
        assertThat(profile.getIdentityVerified()).isTrue();
        assertThat(profile.getQualificationVerified()).isTrue();
    }

    @Test
    @DisplayName("createItem：项目归属、分类、上架状态与价格正确")
    void createItem_shouldLinkOwnerAndCategory() {
        SysUser user = initializer.createUser("服务人员", UserRole.STAFF, LocalDateTime.now().minusDays(30));
        Staff staff = initializer.createStaff(user, false);
        ServiceCategory category = initializer.createCategory();

        ServiceItem item = initializer.createItem(staff, category, "保洁");

        assertThat(item.getOwnerStaffId()).isEqualTo(staff.getId());
        assertThat(item.getCategoryId()).isEqualTo(category.getId());
        assertThat(item.getStatus()).isEqualTo(ServiceItemStatus.ON_SALE);
        assertThat(item.getName()).startsWith("保洁-");
        assertThat(item.getPriceFen()).isEqualTo(10000);
        assertThat(item.getUnit()).isEqualTo("次");
        assertThat(item.getSalesCount()).isZero();
    }

    @Test
    @DisplayName("createCompletedOrder：完成状态、金额与时间字段自洽")
    void createCompletedOrder_shouldFillOrderFields() {
        SysUser customer = initializer.createUser("客户", UserRole.USER, LocalDateTime.now().minusDays(30));
        SysUser staffUser = initializer.createUser("服务人员", UserRole.STAFF, LocalDateTime.now().minusDays(30));
        Staff staff = initializer.createStaff(staffUser, false);
        ServiceItem item = initializer.createItem(staff, initializer.createCategory(), "保洁");
        LocalDateTime completedAt = LocalDateTime.now().minusHours(1);

        ServiceOrder order = initializer.createCompletedOrder(customer, staff, item, completedAt);

        assertThat(order.getOrderNo()).startsWith("CHEAT-");
        assertThat(order.getUserId()).isEqualTo(customer.getId());
        assertThat(order.getStaffId()).isEqualTo(staff.getId());
        assertThat(order.getItemId()).isEqualTo(item.getId());
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(order.getCompletedAt()).isEqualTo(completedAt);
        assertThat(order.getServiceStartAt()).isEqualTo(completedAt.minusHours(2));
        assertThat(order.getServiceEndAt()).isEqualTo(completedAt.minusHours(1));
        assertThat(order.getTotalAmountFen()).isEqualTo(10000L);
        assertThat(order.getCancelFeeFen()).isZero();
        assertThat(order.getRefundedFen()).isZero();
    }

    @Test
    @DisplayName("createEvaluation 与 createValidReport：关联订单、人员与状态正确")
    void createEvaluationAndReport_shouldLinkEntities() {
        SysUser customer = initializer.createUser("客户", UserRole.USER, LocalDateTime.now().minusDays(30));
        SysUser staffUser = initializer.createUser("服务人员", UserRole.STAFF, LocalDateTime.now().minusDays(30));
        Staff staff = initializer.createStaff(staffUser, false);
        ServiceItem item = initializer.createItem(staff, initializer.createCategory(), "保洁");
        ServiceOrder order = initializer.createCompletedOrder(customer, staff, item, LocalDateTime.now().minusHours(1));

        Evaluation evaluation = initializer.createEvaluation(order, 5);
        EvaluationReport report = initializer.createValidReport(evaluation, staff, staffUser);

        assertThat(evaluation.getOrderId()).isEqualTo(order.getId());
        assertThat(evaluation.getUserId()).isEqualTo(customer.getId());
        assertThat(evaluation.getStaffId()).isEqualTo(staff.getId());
        assertThat(evaluation.getRating()).isEqualTo(5);
        assertThat(report.getEvaluationId()).isEqualTo(evaluation.getId());
        assertThat(report.getOrderId()).isEqualTo(order.getId());
        assertThat(report.getStaffId()).isEqualTo(staff.getId());
        assertThat(report.getReporterUserId()).isEqualTo(staffUser.getId());
        assertThat(report.getStatus()).isEqualTo(ReportStatus.VALID);
        assertThat(report.getHandledAt()).isNotNull();
    }

    @Test
    @DisplayName("buildMutualOrderScenario：双向各 N 单与 N 条评价，订单归属正确")
    void buildMutualOrderScenario_shouldCreateBidirectionalData() {
        MutualOrderFixture fixture = initializer.buildMutualOrderScenario(10);

        assertThat(users).hasSize(2);
        assertThat(staffs).hasSize(2);
        assertThat(items).hasSize(2);
        assertThat(orders).hasSize(20);
        assertThat(evaluations).hasSize(20);
        assertThat(orders).extracting(ServiceOrder::getOrderNo).doesNotHaveDuplicates();

        List<ServiceOrder> ordersForA = orders.stream()
                .filter(order -> order.getStaffId().equals(fixture.staffA().getId()))
                .toList();
        assertThat(ordersForA).hasSize(10);
        assertThat(ordersForA).allSatisfy(order ->
                assertThat(order.getUserId()).isEqualTo(fixture.staffUserB().getId()));
    }

    @Test
    @DisplayName("buildNewCustomerReviewScenario：N 个注册 1 天的独立客户，各 1 单 1 评")
    void buildNewCustomerReviewScenario_shouldCreateOneDayOldCustomers() {
        NewCustomerReviewFixture fixture = initializer.buildNewCustomerReviewScenario(20);

        assertThat(fixture.staffUser()).isNotNull();
        // 1 个服务人员账号 + 20 个客户账号
        assertThat(users).hasSize(21);
        List<SysUser> customers = users.stream()
                .filter(user -> user.getRole() == UserRole.USER)
                .toList();
        assertThat(customers).hasSize(20);
        assertThat(orders).hasSize(20);
        assertThat(evaluations).hasSize(20);
        assertThat(customers).allSatisfy(user ->
                assertThat(user.getCreatedAt()).isBefore(LocalDateTime.now().minusHours(23)));
        assertThat(orders).allSatisfy(order ->
                assertThat(order.getStaffId()).isEqualTo(fixture.staff().getId()));
    }

    @Test
    @DisplayName("buildValidReportScenario：N 条举报均为 VALID，举报人为被举报人员")
    void buildValidReportScenario_shouldCreateValidReports() {
        ReportFixture fixture = initializer.buildValidReportScenario(3);

        assertThat(orders).hasSize(3);
        assertThat(evaluations).hasSize(3);
        assertThat(reports).hasSize(3);
        assertThat(reports).allSatisfy(report -> {
            assertThat(report.getStatus()).isEqualTo(ReportStatus.VALID);
            assertThat(report.getStaffId()).isEqualTo(fixture.staff().getId());
            assertThat(report.getReporterUserId()).isEqualTo(fixture.staffUser().getId());
        });
    }

    @Test
    @DisplayName("buildSelfOrderScenario：项目归属于当前服务人员")
    void buildSelfOrderScenario_shouldOwnItem() {
        SelfOrderFixture fixture = initializer.buildSelfOrderScenario();

        assertThat(fixture.staffUser()).isNotNull();
        assertThat(fixture.staff().getUserId()).isEqualTo(fixture.staffUser().getId());
        assertThat(fixture.item().getOwnerStaffId()).isEqualTo(fixture.staff().getId());
        assertThat(orders).isEmpty();
    }
}
