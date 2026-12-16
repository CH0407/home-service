package com.homeservice.config;

import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffProfile;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.SysUserPermission;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.PlatformConfigRepository;
import com.homeservice.repository.StaffIncomeRecordRepository;
import com.homeservice.repository.StaffProfileRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScheduleRepository;
import com.homeservice.repository.StaffScoreRepository;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 用内存仓储替身验证种子数据的数量、状态覆盖、密码加密与幂等性，
 * 不依赖本地 MySQL，`mvn test` 即可执行。
 */
class DataSeederTest {

    private static final String SEED_PASSWORD = "Test@1234";

    private final Map<String, SysUser> users = new LinkedHashMap<>();
    private final Map<String, ServiceCategory> categories = new LinkedHashMap<>();
    private final Map<String, ServiceItem> items = new LinkedHashMap<>();
    private final Map<String, ServiceOrder> orders = new LinkedHashMap<>();
    private final Map<String, SysPermission> permissions = new LinkedHashMap<>();
    private final Map<String, SysUserPermission> grants = new LinkedHashMap<>();
    private final Map<Long, Staff> staffRows = new LinkedHashMap<>();
    private final Map<Long, StaffScore> scores = new LinkedHashMap<>();
    private final Map<Long, StaffProfile> profiles = new LinkedHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    private DataSeeder seeder;

    @BeforeEach
    void setUp() {
        users.clear();
        categories.clear();
        items.clear();
        orders.clear();
        permissions.clear();
        grants.clear();
        staffRows.clear();
        scores.clear();
        profiles.clear();

        SysUserRepository userRepository = mock(SysUserRepository.class);
        SysPermissionRepository permissionRepository = mock(SysPermissionRepository.class);
        SysUserPermissionRepository userPermissionRepository = mock(SysUserPermissionRepository.class);
        ServiceCategoryRepository categoryRepository = mock(ServiceCategoryRepository.class);
        ServiceItemRepository itemRepository = mock(ServiceItemRepository.class);
        ServiceOrderRepository orderRepository = mock(ServiceOrderRepository.class);
        StaffRepository staffRepository = mock(StaffRepository.class);
        StaffProfileRepository staffProfileRepository = mock(StaffProfileRepository.class);
        StaffScoreRepository staffScoreRepository = mock(StaffScoreRepository.class);
        StaffScheduleRepository staffScheduleRepository = mock(StaffScheduleRepository.class);
        StaffIncomeRecordRepository staffIncomeRecordRepository = mock(StaffIncomeRecordRepository.class);
        PlatformConfigRepository platformConfigRepository = mock(PlatformConfigRepository.class);

        when(staffScheduleRepository.existsByStaffIdAndWorkDateAndStartTime(anyLong(), any(), any()))
                .thenReturn(false);
        when(staffScheduleRepository.save(any(com.homeservice.entity.StaffSchedule.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(staffRepository.findByUserId(anyLong())).thenAnswer(invocation -> staffRows.values().stream()
                .filter(row -> row.getUserId().equals(invocation.getArgument(0)))
                .findFirst());
        when(staffRepository.findAll()).thenAnswer(invocation -> List.copyOf(staffRows.values()));
        when(staffRepository.save(any(Staff.class))).thenAnswer(invocation -> {
            Staff staff = invocation.getArgument(0);
            if (staff.getId() == null) {
                staff.setId(sequence.incrementAndGet());
            }
            staffRows.put(staff.getId(), staff);
            return staff;
        });
        when(staffProfileRepository.existsByUserId(anyLong()))
                .thenAnswer(invocation -> profiles.containsKey(invocation.getArgument(0)));
        when(staffProfileRepository.save(any(StaffProfile.class))).thenAnswer(invocation -> {
            StaffProfile profile = invocation.getArgument(0);
            profiles.put(profile.getUserId(), profile);
            return profile;
        });
        when(staffScoreRepository.existsByUserId(anyLong()))
                .thenAnswer(invocation -> scores.containsKey(invocation.getArgument(0)));
        when(staffScoreRepository.save(any(StaffScore.class))).thenAnswer(invocation -> {
            StaffScore score = invocation.getArgument(0);
            if (score.getId() == null) {
                score.setId(sequence.incrementAndGet());
            }
            scores.put(score.getUserId(), score);
            return score;
        });

        when(userRepository.existsByUsername(anyString()))
                .thenAnswer(invocation -> users.containsKey(invocation.getArgument(0)));
        when(userRepository.findByUsername(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(users.get(invocation.getArgument(0))));
        when(userRepository.save(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            if (user.getId() == null) {
                user.setId(sequence.incrementAndGet());
            }
            users.put(user.getUsername(), user);
            return user;
        });

        when(permissionRepository.findByCode(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(permissions.get(invocation.getArgument(0))));
        when(permissionRepository.save(any(SysPermission.class))).thenAnswer(invocation -> {
            SysPermission permission = invocation.getArgument(0);
            if (permission.getId() == null) {
                permission.setId(sequence.incrementAndGet());
            }
            permissions.put(permission.getCode(), permission);
            return permission;
        });
        when(userPermissionRepository.existsByIdUserIdAndIdPermissionId(anyLong(), anyLong()))
                .thenAnswer(invocation -> grants.containsKey(
                        invocation.getArgument(0) + "#" + invocation.getArgument(1)));
        when(userPermissionRepository.save(any(SysUserPermission.class))).thenAnswer(invocation -> {
            SysUserPermission grant = invocation.getArgument(0);
            grants.put(grant.getId().getUserId() + "#" + grant.getId().getPermissionId(), grant);
            return grant;
        });

        when(categoryRepository.findByName(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(categories.get(invocation.getArgument(0))));
        when(categoryRepository.save(any(ServiceCategory.class))).thenAnswer(invocation -> {
            ServiceCategory category = invocation.getArgument(0);
            if (category.getId() == null) {
                category.setId(sequence.incrementAndGet());
            }
            categories.put(category.getName(), category);
            return category;
        });

        when(itemRepository.findByCategoryIdAndName(anyLong(), anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(
                        items.get(invocation.getArgument(0) + "#" + invocation.getArgument(1))));
        when(itemRepository.save(any(ServiceItem.class))).thenAnswer(invocation -> {
            ServiceItem item = invocation.getArgument(0);
            if (item.getId() == null) {
                item.setId(sequence.incrementAndGet());
            }
            items.put(item.getCategoryId() + "#" + item.getName(), item);
            return item;
        });

        when(orderRepository.existsByOrderNo(anyString()))
                .thenAnswer(invocation -> orders.containsKey(invocation.getArgument(0)));
        when(orderRepository.save(any(ServiceOrder.class))).thenAnswer(invocation -> {
            ServiceOrder order = invocation.getArgument(0);
            if (order.getId() == null) {
                order.setId(sequence.incrementAndGet());
            }
            orders.put(order.getOrderNo(), order);
            return order;
        });

        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
        seeder = new DataSeeder(userRepository, permissionRepository, userPermissionRepository,
                categoryRepository, itemRepository, orderRepository, staffRepository,
                staffProfileRepository, staffScoreRepository, staffScheduleRepository,
                staffIncomeRecordRepository, platformConfigRepository, passwordEncoder);
    }

    @Test
    @DisplayName("权限点 43 个，admin01 授权 19 项且不含交易类权限")
    void seed_permissionsShouldMatchDocs() {
        seeder.run();

        assertThat(permissions).hasSize(43)
                .containsKeys("item:update", "refund:create", "audit:view", "staff_application:review",
                        "staff:manage", "evaluation:report", "evaluation:report_handle", "ranking:config",
                        "complaint:view", "complaint:handle", "platform:config");
        assertThat(grants).hasSize(19);

        java.util.Set<String> grantedCodes = grants.values().stream()
                .map(grant -> permissions.values().stream()
                        .filter(permission -> permission.getId().equals(grant.getId().getPermissionId()))
                        .findFirst().orElseThrow().getCode())
                .collect(java.util.stream.Collectors.toSet());
        assertThat(grantedCodes)
                .contains("staff_application:review", "staff:manage", "item:update", "order:view_all",
                        "refund:create", "evaluation:report_handle")
                .doesNotContain("order:create", "order:view_own", "order:cancel_own",
                        "order:reschedule", "payment:create", "payment:view_own");
    }

    @Test
    @DisplayName("首次执行：27 个账号 / 10 个分类 / 50 个项目 / 20 笔订单 / 5 个服务人员")
    void seed_shouldCreateAllExpectedRows() {
        seeder.run();

        assertThat(users).hasSize(27);
        assertThat(categories).hasSize(10);
        assertThat(items).hasSize(50);
        assertThat(orders).hasSize(20);

        // 4 种角色都有代表账号
        assertThat(users.values()).filteredOn(u -> u.getRole() == UserRole.USER).hasSize(20);
        assertThat(users.values()).filteredOn(u -> u.getRole() == UserRole.STAFF).hasSize(5);
        assertThat(users.get("admin01").getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(users.get("root01").getRole()).isEqualTo(UserRole.SUPER_ADMIN);

        // 客户编号 2024001 - 2024020；服务人员编号 staff01 - staff05
        assertThat(users).containsKeys("2024001", "2024020", "staff01", "staff05");

        // 手机号互不重复，且全部为 1380000 开头的虚构号段
        assertThat(users.values()).extracting(SysUser::getPhone).doesNotHaveDuplicates()
                .allMatch(phone -> phone.startsWith("1380000"));
    }

    @Test
    @DisplayName("服务项目覆盖全部状态，且每个分类 5 个项目")
    void seed_itemsShouldCoverAllStatuses() {
        seeder.run();

        assertThat(items.values()).extracting(ServiceItem::getStatus)
                .contains(ServiceItemStatus.ON_SALE, ServiceItemStatus.OFF_SHELF);
        assertThat(items.values().stream()
                .collect(java.util.stream.Collectors.groupingBy(ServiceItem::getCategoryId, java.util.stream.Collectors.counting()))
                .values()).allMatch(count -> count == 5);
    }

    @Test
    @DisplayName("订单覆盖 5 种状态，下单时间与金额自洽")
    void seed_ordersShouldCoverAllStatuses() {
        seeder.run();

        assertThat(orders.values()).extracting(ServiceOrder::getStatus)
                .containsExactlyInAnyOrderElementsOf(
                        List.of(OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED,
                                OrderStatus.COMPLETED, OrderStatus.CANCELLED, OrderStatus.REJECTED,
                                OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED,
                                OrderStatus.COMPLETED, OrderStatus.CANCELLED, OrderStatus.REJECTED,
                                OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED,
                                OrderStatus.COMPLETED, OrderStatus.CANCELLED, OrderStatus.REJECTED,
                                OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED,
                                OrderStatus.COMPLETED, OrderStatus.CANCELLED, OrderStatus.REJECTED));

        assertThat(orders.values()).allSatisfy(order -> {
            assertThat(order.getTotalAmountFen())
                    .isEqualTo((long) order.getUnitPriceFen() * order.getQuantity());
            assertThat(order.getServiceStartAt()).isNotNull();
            assertThat(order.getContactPhone()).startsWith("1380000");
        });

        // 已确认订单的上门时间各不相同，避免生成列唯一索引冲突
        assertThat(orders.values().stream()
                .filter(order -> order.getStatus() == OrderStatus.CONFIRMED)
                .map(ServiceOrder::getServiceStartAt)
                .distinct()
                .count()).isEqualTo(4);
    }

    @Test
    @DisplayName("服务人员种子：5 份档案 + 认证 + 排名得分，姓名均为中文且绑定 STAFF 账号")
    void seed_staffShouldBeComplete() {
        seeder.run();

        assertThat(staffRows).hasSize(5);
        assertThat(profiles).hasSize(5);
        assertThat(scores).hasSize(5);
        assertThat(staffRows.values()).allSatisfy(staff -> {
            assertThat(staff.getName()).isNotBlank().doesNotContain("?");
            assertThat(staff.getServiceType()).isNotBlank().doesNotContain("?");
            assertThat(staff.getIntro()).isNotBlank();
            SysUser account = users.values().stream()
                    .filter(user -> user.getId().equals(staff.getUserId()))
                    .findFirst().orElseThrow();
            assertThat(account.getRole()).isEqualTo(UserRole.STAFF);
        });
        assertThat(scores.values()).extracting(StaffScore::getLevel)
                .containsExactlyInAnyOrder(com.homeservice.entity.enums.ScoreLevel.EXCELLENT,
                        com.homeservice.entity.enums.ScoreLevel.EXCELLENT,
                        com.homeservice.entity.enums.ScoreLevel.GOOD,
                        com.homeservice.entity.enums.ScoreLevel.GOOD,
                        com.homeservice.entity.enums.ScoreLevel.PASS);
    }

    @Test
    @DisplayName("历史乱码档案：修复中文姓名并改绑到 STAFF 账号")
    void seed_shouldRepairCorruptedStaffRecord() {
        // 模拟旧版遗留数据：乱码姓名且绑定在客户账号上
        long customerId = 1L;
        Staff dirty = new Staff();
        dirty.setUserId(customerId);
        dirty.setName("????");
        dirty.setServiceType("??");
        dirty.setPhone("13800000002");
        dirty.setStatus(com.homeservice.entity.enums.StaffStatus.IDLE);
        dirty.setServedCount(0);
        dirty.setBlockedFlag(Boolean.FALSE);
        dirty.setId(sequence.incrementAndGet());
        staffRows.put(dirty.getId(), dirty);

        seeder.run();

        Staff repaired = staffRows.get(dirty.getId());
        assertThat(repaired.getName()).isNotBlank().doesNotContain("?");
        assertThat(repaired.getServiceType()).doesNotContain("?");
        SysUser boundAccount = users.values().stream()
                .filter(user -> user.getId().equals(repaired.getUserId()))
                .findFirst().orElseThrow();
        assertThat(boundAccount.getRole()).isEqualTo(UserRole.STAFF);
        assertThat(staffRows).hasSize(5);
    }

    @Test
    @DisplayName("密码统一为 Test@1234 且以 BCrypt 哈希入库")
    void seed_passwordShouldBeBcryptHashed() {
        seeder.run();

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        assertThat(users.values()).allSatisfy(user -> {
            assertThat(user.getPassword()).isNotEqualTo(SEED_PASSWORD).startsWith("$2");
            assertThat(encoder.matches(SEED_PASSWORD, user.getPassword())).isTrue();
        });
    }

    @Test
    @DisplayName("重复执行不会新增数据（幂等）")
    void seed_shouldBeIdempotent() {
        seeder.run();
        int userCount = users.size();
        int categoryCount = categories.size();
        int itemCount = items.size();
        int orderCount = orders.size();
        int staffCount = staffRows.size();
        int scoreCount = scores.size();

        seeder.run();
        seeder.run();

        assertThat(users).hasSize(userCount);
        assertThat(categories).hasSize(categoryCount);
        assertThat(items).hasSize(itemCount);
        assertThat(orders).hasSize(orderCount);
        assertThat(staffRows).hasSize(staffCount);
        assertThat(scores).hasSize(scoreCount);
    }
}
