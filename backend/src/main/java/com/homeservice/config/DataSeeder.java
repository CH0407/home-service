package com.homeservice.config;

import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffIncomeRecord;
import com.homeservice.entity.StaffProfile;
import com.homeservice.entity.StaffSchedule;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.SysUserPermission;
import com.homeservice.entity.SysUserPermissionId;
import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.IncomeStatus;
import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.PlatformConfigRepository;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffIncomeRecordRepository;
import com.homeservice.repository.StaffProfileRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScheduleRepository;
import com.homeservice.repository.StaffScoreRepository;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 开发环境种子数据初始化器。
 *
 * <p>只在 {@code dev} profile 下注册为 Bean，生产环境（standalone / prod）不会加载，
 * 从机制上避免误在生产库写入测试数据。</p>
 *
 * <p>覆盖范围：</p>
 * <ol>
 *     <li>3 个角色：user / admin / superadmin。当前库结构把角色放在 {@code sys_user.role} 列；
 *         权限点写入 {@code sys_permission}，管理员授权写入 {@code sys_user_permission}，
 *         超级管理员按角色拥有全部权限（交易类除外），用户与服务人员不写授权表。</li>
 *     <li>10 个服务分类。</li>
 *     <li>27 个测试账号：20 个客户（编号 2024001 - 2024020）、5 个服务人员（staff01 - staff05）、
 *         admin01、root01，统一密码 {@code Test@1234}，密码经 BCrypt 加密后落库，库中不保存明文。</li>
 *     <li>5 份服务人员档案、认证档案与排名得分，覆盖优秀 / 良好 / 合格三种等级。</li>
 *     <li>50 个服务项目（10 个分类 × 5 个），覆盖 {@link ServiceItemStatus} 的全部取值。</li>
 *     <li>20 笔订单，覆盖 {@link OrderStatus} 的全部 5 种状态。</li>
 * </ol>
 *
 * <p><b>幂等性</b>：所有写入都先按业务唯一键查一次（账号用 username、分类用 name、
 * 项目用 categoryId + name、订单用 orderNo），已存在则跳过。因此重复启动 Spring Boot
 * 不会触发主键或唯一键冲突，也不会重复插入；中途失败后重启可以继续补齐缺失数据。</p>
 *
 * <p><b>数据安全</b>：姓名统一使用「测试客户 / 测试管理员」这类虚构称呼，
 * 手机号统一使用 1380000 开头的虚构号段，地址为虚构地址，不含任何真实个人信息。</p>
 */
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    /** 所有种子账号的统一密码（仅开发环境使用）。 */
    private static final String SEED_PASSWORD = "Test@1234";

    /** 客户账号编号区间：2024001 - 2024020。 */
    private static final int FIRST_CUSTOMER_NO = 2024001;
    private static final int CUSTOMER_COUNT = 20;

    /** 管理员与超级管理员账号。 */
    private static final String ADMIN_USERNAME = "admin01";
    private static final String ROOT_USERNAME = "root01";

    /** 服务人员账号前缀：staff01 - staff05。 */
    private static final String STAFF_USERNAME_PREFIX = "staff";
    private static final int STAFF_COUNT = 5;

    /** 订单数量，按 5 种状态均分。 */
    private static final int ORDER_COUNT = 20;

    private static final List<OrderStatus> ORDER_STATUSES = List.of(
            OrderStatus.PENDING_CONFIRM,
            OrderStatus.CONFIRMED,
            OrderStatus.COMPLETED,
            OrderStatus.CANCELLED,
            OrderStatus.REJECTED);

    private final SysUserRepository userRepository;
    private final SysPermissionRepository permissionRepository;
    private final SysUserPermissionRepository userPermissionRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final ServiceItemRepository itemRepository;
    private final ServiceOrderRepository orderRepository;
    private final StaffRepository staffRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final StaffScoreRepository staffScoreRepository;
    private final StaffScheduleRepository staffScheduleRepository;
    private final StaffIncomeRecordRepository staffIncomeRecordRepository;
    private final PlatformConfigRepository platformConfigRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        log.info("[DataSeeder] 开发环境种子数据初始化开始（账号 / 权限 / 分类 / 项目 / 订单 / 人员排名）");

        SeedAccounts accounts = seedRolesAndAccounts();
        Map<String, SysPermission> permissions = seedPermissions();
        seedAdminPermissions(accounts.admin(), permissions);
        List<ServiceCategory> categories = seedCategories();
        List<ServiceItem> items = seedItems(categories);
        int createdOrders = seedOrders(accounts.customers(), items);
        int createdProfiles = seedStaffProfiles(accounts.customers());
        int createdStaff = seedStaffMembers(accounts.staff());
        int createdSchedules = seedStaffSchedules();
        int createdIncomes = seedStaffIncomes();

        log.info("[DataSeeder] 初始化结束：权限点 {} 个、admin01 授权就绪；本次新增订单 {} 条、认证档案 {} 条、"
                        + "服务人员档案 {} 条、排班 {} 段、结算明细 {} 条；重复启动时已存在的数据会自动跳过",
                permissions.size(), createdOrders, createdProfiles, createdStaff, createdSchedules, createdIncomes);
    }

    // ------------------------------------------------------------------
    // 1. 角色 + 账号
    // ------------------------------------------------------------------

    /**
     * 初始化 3 个角色对应的代表账号，并返回 20 个客户账号。
     *
     * <p>角色以 {@code sys_user.role} 的枚举值落地：</p>
     * <ul>
     *     <li>{@code user} → {@link UserRole#USER}，代表账号为 2024001 - 2024020；</li>
     *     <li>{@code admin} → {@link UserRole#ADMIN}，代表账号 admin01；</li>
     *     <li>{@code superadmin} → {@link UserRole#SUPER_ADMIN}，代表账号 root01。</li>
     * </ul>
     */
    private SeedAccounts seedRolesAndAccounts() {
        List<SysUser> customers = new ArrayList<>(CUSTOMER_COUNT);
        int created = 0;

        for (int i = 0; i < CUSTOMER_COUNT; i++) {
            String username = String.valueOf(FIRST_CUSTOMER_NO + i);
            boolean exists = userRepository.existsByUsername(username);
            SysUser customer = ensureAccount(
                    username,
                    String.format("1380000%04d", i + 1),
                    "测试客户" + username,
                    UserRole.USER);
            if (!exists) {
                created++;
            }
            customers.add(customer);
        }

        SysUser admin = ensureAccount(ADMIN_USERNAME, "13800000091", "测试管理员", UserRole.ADMIN);
        SysUser root = ensureAccount(ROOT_USERNAME, "13800000092", "测试超级管理员", UserRole.SUPER_ADMIN);

        List<SysUser> staffAccounts = new ArrayList<>(STAFF_COUNT);
        for (int i = 0; i < STAFF_COUNT; i++) {
            StaffSeed seed = STAFF_SEEDS.get(i);
            staffAccounts.add(ensureAccount(seed.username(), seed.phone(),
                    "测试服务人员" + (i + 1), UserRole.STAFF));
        }

        log.info("[DataSeeder] 角色就绪：user（{} 个客户账号，本次新增 {}）/ staff（{}）/ admin（{}）/ superadmin（{}）",
                customers.size(), created, staffAccounts.size(), admin.getUsername(), root.getUsername());
        return new SeedAccounts(customers, staffAccounts, admin, root);
    }

    /** 按 username 幂等创建账号；已存在则直接返回。 */
    private SysUser ensureAccount(String username, String phone, String nickname, UserRole role) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            SysUser user = new SysUser();
            user.setUsername(username);
            user.setPhone(phone);
            // 统一密码经 BCrypt 加密，库中只留哈希
            user.setPassword(passwordEncoder.encode(SEED_PASSWORD));
            user.setNickname(nickname);
            user.setRole(role);
            user.setStatus(UserStatus.ACTIVE);
            return userRepository.save(user);
        });
    }

    // ------------------------------------------------------------------
    // 2. 权限字典 + 管理员授权
    // ------------------------------------------------------------------

    /**
     * 幂等初始化权限字典：按 {@code code} 查重，不存在则新增，存在则同步名称、模块、类型与说明。
     *
     * <p>权限点与 docs/04-权限.md 第一节完全一致；{@code type} 取 菜单 / 操作 / 数据。</p>
     */
    private Map<String, SysPermission> seedPermissions() {
        Map<String, SysPermission> permissions = new LinkedHashMap<>();
        int created = 0;
        int updated = 0;

        for (PermissionSeed seed : PERMISSION_SEEDS) {
            SysPermission permission = permissionRepository.findByCode(seed.code()).orElse(null);
            if (permission == null) {
                permission = new SysPermission();
                permission.setCode(seed.code());
                permission.setName(seed.name());
                permission.setModule(seed.module());
                permission.setType(seed.type());
                permission.setDescription(seed.description());
                permission = permissionRepository.save(permission);
                created++;
            } else if (syncPermission(permission, seed)) {
                permissionRepository.save(permission);
                updated++;
            }
            permissions.put(seed.code(), permission);
        }

        log.info("[DataSeeder] 权限点就绪：共 {} 个（本次新增 {}，同步更新 {}）；"
                        + "交易类权限不授予管理员/超级管理员",
                permissions.size(), created, updated);
        return permissions;
    }

    /** 文档字段变化时同步字典，保持库内数据与 docs/04-权限.md 一致。 */
    private boolean syncPermission(SysPermission permission, PermissionSeed seed) {
        boolean changed = false;
        if (!seed.name().equals(permission.getName())) {
            permission.setName(seed.name());
            changed = true;
        }
        if (!seed.module().equals(permission.getModule())) {
            permission.setModule(seed.module());
            changed = true;
        }
        if (!seed.type().equals(permission.getType())) {
            permission.setType(seed.type());
            changed = true;
        }
        if (!seed.description().equals(permission.getDescription())) {
            permission.setDescription(seed.description());
            changed = true;
        }
        return changed;
    }

    /**
     * 给 admin01 逐项授予运营管理权限（docs/04-权限.md 第二节 2.3 的 15 项），授权人为 root01。
     *
     * <p>超级管理员按角色拥有全部权限（交易类除外），不写 {@code sys_user_permission}；
     * 用户与服务人员不写授权表。</p>
     */
    private int seedAdminPermissions(SysUser admin, Map<String, SysPermission> permissions) {
        SysUser root = userRepository.findByUsername(ROOT_USERNAME).orElse(null);
        Long grantedBy = root == null ? null : root.getId();
        int created = 0;

        for (String code : ADMIN_PERMISSION_CODES) {
            SysPermission permission = permissions.get(code);
            if (permission == null) {
                throw new IllegalStateException("管理员权限点未定义: " + code);
            }
            boolean exists = userPermissionRepository
                    .existsByIdUserIdAndIdPermissionId(admin.getId(), permission.getId());
            if (!exists) {
                SysUserPermission grant = new SysUserPermission();
                grant.setId(new SysUserPermissionId(admin.getId(), permission.getId()));
                grant.setGrantedBy(grantedBy);
                userPermissionRepository.save(grant);
                created++;
            }
        }

        log.info("[DataSeeder] 管理员授权就绪：admin01 共 {} 项（本次新增 {}）；"
                        + "超级管理员按角色全量、不写授权表；用户/服务人员不授权",
                ADMIN_PERMISSION_CODES.size(), created);
        return created;
    }

    // ------------------------------------------------------------------
    // 3. 服务分类
    // ------------------------------------------------------------------

    private List<ServiceCategory> seedCategories() {
        List<ServiceCategory> categories = new ArrayList<>(CATEGORY_SEEDS.size());
        int created = 0;

        for (CategorySeed seed : CATEGORY_SEEDS) {
            ServiceCategory category = categoryRepository.findByName(seed.name()).orElse(null);
            if (category == null) {
                ServiceCategory entity = new ServiceCategory();
                entity.setName(seed.name());
                entity.setSortOrder(seed.sortOrder());
                entity.setEnabled(Boolean.TRUE);
                category = categoryRepository.save(entity);
                created++;
            }
            categories.add(category);
        }

        log.info("[DataSeeder] 服务分类就绪：共 {} 个（本次新增 {}）", categories.size(), created);
        return categories;
    }

    // ------------------------------------------------------------------
    // 4. 服务项目
    // ------------------------------------------------------------------

    /**
     * 每个分类 5 个项目，合计 50 个；每个分类的最后一项固定为「下架」，
     * 使 {@link ServiceItemStatus} 的 ON_SALE / OFF_SHELF 都有数据。
     */
    private List<ServiceItem> seedItems(List<ServiceCategory> categories) {
        List<ServiceItem> items = new ArrayList<>(50);
        int created = 0;

        for (int c = 0; c < CATEGORY_SEEDS.size(); c++) {
            ServiceCategory category = categories.get(c);
            List<ItemSeed> seeds = CATEGORY_SEEDS.get(c).items();

            for (int i = 0; i < seeds.size(); i++) {
                ItemSeed seed = seeds.get(i);
                ServiceItem item = itemRepository
                        .findByCategoryIdAndName(category.getId(), seed.name())
                        .orElse(null);
                if (item == null) {
                    ServiceItem entity = new ServiceItem();
                    entity.setCategoryId(category.getId());
                    entity.setName(seed.name());
                    entity.setSummary(seed.summary());
                    entity.setPriceFen(seed.priceFen());
                    entity.setUnit(seed.unit());
                    entity.setDurationMinutes(seed.durationMinutes());
                    entity.setDescription(seed.summary() + "（开发环境种子数据）");
                    entity.setStatus(i == seeds.size() - 1
                            ? ServiceItemStatus.OFF_SHELF
                            : ServiceItemStatus.ON_SALE);
                    entity.setSalesCount(10 + c * 5 + i);
                    item = itemRepository.save(entity);
                    created++;
                }
                items.add(item);
            }
        }

        long onSale = items.stream().filter(it -> it.getStatus() == ServiceItemStatus.ON_SALE).count();
        log.info("[DataSeeder] 服务项目就绪：共 {} 个（本次新增 {}），其中上架 {} 个、下架 {} 个",
                items.size(), created, onSale, items.size() - onSale);
        return items;
    }

    // ------------------------------------------------------------------
    // 5. 订单
    // ------------------------------------------------------------------

    /**
     * 生成 20 笔订单，按 {@link OrderStatus} 的 5 种状态循环均分。
     *
     * <p>注意：{@code service_order} 上有「已确认订单的项目 + 30 分钟时间片」唯一索引，
     * 因此每笔订单的上门时间都落在不同日期，避免 CONFIRMED 状态互相冲突。</p>
     */
    private int seedOrders(List<SysUser> customers, List<ServiceItem> items) {
        List<ServiceItem> sellable = items.stream()
                .filter(item -> item.getStatus() == ServiceItemStatus.ON_SALE)
                .toList();
        LocalDate baseDate = LocalDate.now().plusDays(1);
        LocalDateTime now = LocalDateTime.now();
        int created = 0;

        for (int i = 0; i < ORDER_COUNT; i++) {
            String orderNo = String.format("DEV-SEED-%05d", i + 1);
            if (orderRepository.existsByOrderNo(orderNo)) {
                continue;
            }

            OrderStatus status = ORDER_STATUSES.get(i % ORDER_STATUSES.size());
            ServiceItem item = sellable.get((i * 3) % sellable.size());
            SysUser customer = customers.get(i % customers.size());
            int quantity = 1 + (i % 3);
            LocalDateTime serviceStart = baseDate.plusDays(i).atTime(9 + (i % 8), 0);

            ServiceOrder order = new ServiceOrder();
            order.setOrderNo(orderNo);
            order.setUserId(customer.getId());
            order.setItemId(item.getId());
            order.setAddressId(null);
            order.setContactName(customer.getNickname());
            order.setContactPhone(customer.getPhone());
            order.setAddressText("上海市测试区示例路 " + (100 + i) + " 号（虚构地址）");
            order.setItemNameSnapshot(item.getName());
            order.setUnitPriceFen(item.getPriceFen());
            order.setQuantity(quantity);
            order.setTotalAmountFen((long) item.getPriceFen() * quantity);
            order.setStatus(status);
            order.setServiceStartAt(serviceStart);
            order.setServiceEndAt(item.getDurationMinutes() == null
                    ? null
                    : serviceStart.plusMinutes(item.getDurationMinutes()));
            order.setRemark("开发环境种子数据");
            applyStatusTimeline(order, status, serviceStart, now);

            orderRepository.save(order);
            created++;
        }

        log.info("[DataSeeder] 订单就绪：目标 {} 条（本次新增 {}），覆盖状态 {}",
                ORDER_COUNT, created, ORDER_STATUSES);
        return created;
    }

    /**
     * 为种子客户中已建立服务人员档案的账号补齐认证档案。
     * 只新增缺失记录，已存在则跳过，不覆盖已有认证结果。
     */
    private int seedStaffProfiles(List<SysUser> customers) {
        int created = 0;
        for (SysUser customer : customers) {
            if (staffProfileRepository.existsByUserId(customer.getId())) {
                continue;
            }
            Staff staff = staffRepository.findByUserId(customer.getId()).orElse(null);
            if (staff == null) {
                continue;
            }
            StaffProfile profile = new StaffProfile();
            profile.setUserId(customer.getId());
            profile.setIdentityVerified(Boolean.TRUE);
            profile.setQualificationVerified(Boolean.TRUE);
            staffProfileRepository.save(profile);
            created++;
        }
        log.info("[DataSeeder] 服务人员认证档案就绪：本次新增 {} 条，已存在记录自动跳过", created);
        return created;
    }

    /**
     * 初始化服务人员：5 个 STAFF 账号 + 人员档案 + 认证档案 + 排名得分。
     *
     * <p>同时修复历史遗留的乱码档案：姓名只有一个或多个 {@code ?} 的人员记录会被改写为中文姓名，
     * 并重新绑定到独立的 STAFF 账号（此前曾错误绑定到客户账号）。</p>
     */
    private int seedStaffMembers(List<SysUser> staffAccounts) {
        List<Staff> corrupted = new ArrayList<>(staffRepository.findAll().stream()
                .filter(this::isCorruptedStaff)
                .toList());
        int created = 0;
        int repaired = 0;

        for (int i = 0; i < STAFF_SEEDS.size() && i < staffAccounts.size(); i++) {
            StaffSeed seed = STAFF_SEEDS.get(i);
            SysUser account = staffAccounts.get(i);
            Staff staff = staffRepository.findByUserId(account.getId()).orElse(null);
            if (staff != null) {
                Long staffId = staff.getId();
                corrupted.removeIf(row -> row.getId() != null && row.getId().equals(staffId));
            }

            boolean fill = false;
            if (staff == null && !corrupted.isEmpty()) {
                // 优先改绑历史乱码档案，避免残留脏数据
                staff = corrupted.remove(0);
                staff.setUserId(account.getId());
                fill = true;
                repaired++;
            } else if (staff == null) {
                staff = new Staff();
                staff.setUserId(account.getId());
                fill = true;
                created++;
            } else if (isCorruptedStaff(staff)) {
                fill = true;
                repaired++;
            }

            if (fill) {
                applyStaffSeed(staff, seed, account);
                staffRepository.save(staff);
            }
            seedStaffProfile(account.getId());
            seedStaffScore(account.getId(), seed);
        }

        log.info("[DataSeeder] 服务人员就绪：账号 {} 个，本次新增档案 {} 条、修复乱码档案 {} 条，排名得分已就绪",
                staffAccounts.size(), created, repaired);
        return created;
    }

    /**
     * 为已公开的服务人员补齐未来 7 天排班：每天 09:00–12:00、13:00–18:00。
     * 同一人员同一开始时间已存在则跳过，保证重复启动幂等。
     */
    private int seedStaffSchedules() {
        int created = 0;
        LocalDate today = LocalDate.now();
        for (Staff staff : staffRepository.findAll()) {
            if (staff.getStatus() == StaffStatus.PENDING_REVIEW || staff.getStatus() == StaffStatus.REJECTED) {
                continue;
            }
            for (int day = 0; day < 7; day++) {
                LocalDate workDate = today.plusDays(day);
                created += ensureSchedule(staff.getId(), workDate, LocalTime.of(9, 0), LocalTime.of(12, 0));
                created += ensureSchedule(staff.getId(), workDate, LocalTime.of(13, 0), LocalTime.of(18, 0));
            }
        }
        log.info("[DataSeeder] 服务人员排班就绪：本次新增 {} 段（未来 7 天，重复启动自动跳过）", created);
        return created;
    }

    private int ensureSchedule(Long staffId, LocalDate workDate, LocalTime start, LocalTime end) {
        if (staffScheduleRepository.existsByStaffIdAndWorkDateAndStartTime(staffId, workDate, start)) {
            return 0;
        }
        StaffSchedule schedule = new StaffSchedule();
        schedule.setStaffId(staffId);
        schedule.setWorkDate(workDate);
        schedule.setStartTime(start);
        schedule.setEndTime(end);
        staffScheduleRepository.save(schedule);
        return 1;
    }

    /**
     * 为演示结算页补齐数据：已完成的种子订单轮流绑定服务人员，并按参数中心的抽成比例生成 T+1 明细。
     * 已有明细的订单跳过，重复启动不会重复计费。
     */
    private int seedStaffIncomes() {
        List<Staff> staffs = staffRepository.findAll();
        if (staffs.isEmpty()) {
            return 0;
        }
        BigDecimal rate = platformConfigRepository.findById("settlement.commission_rate")
                .map(config -> new BigDecimal(config.getConfigValue()))
                .orElse(new BigDecimal("0.05"));
        int index = 0;
        int created = 0;
        for (ServiceOrder order : orderRepository.findAll()) {
            if (order.getStatus() != OrderStatus.COMPLETED) {
                continue;
            }
            Staff staff = staffs.get(index++ % staffs.size());
            if (order.getStaffId() == null) {
                order.setStaffId(staff.getId());
                orderRepository.save(order);
            }
            if (staffIncomeRecordRepository.existsByOrderId(order.getId())) {
                continue;
            }
            long gross = order.getTotalAmountFen() == null ? 0L : order.getTotalAmountFen();
            long commission = BigDecimal.valueOf(gross).multiply(rate)
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
            StaffIncomeRecord record = new StaffIncomeRecord();
            record.setStaffId(staff.getId());
            record.setOrderId(order.getId());
            record.setOrderNo(order.getOrderNo());
            record.setGrossAmountFen(gross);
            record.setCommissionRate(rate);
            record.setCommissionFen(commission);
            record.setNetAmountFen(gross - commission);
            record.setSettleDate(LocalDate.now());
            record.setStatus(IncomeStatus.PENDING);
            staffIncomeRecordRepository.save(record);
            created++;
        }
        log.info("[DataSeeder] 结算明细就绪：本次新增 {} 条（抽成比例 {}）", created, rate);
        return created;
    }

    /** 姓名缺失或为纯问号的历史脏数据。 */
    private boolean isCorruptedStaff(Staff staff) {
        String name = staff.getName();
        return name == null || name.isBlank() || name.chars().allMatch(ch -> ch == '?' || Character.isWhitespace(ch));
    }

    private void applyStaffSeed(Staff staff, StaffSeed seed, SysUser account) {
        staff.setName(seed.name());
        staff.setGender(seed.gender());
        staff.setPhone(seed.phone());
        staff.setServiceType(seed.serviceType());
        staff.setYearsOfExperience(seed.yearsOfExperience());
        staff.setRating(seed.rating());
        staff.setServedCount(seed.servedCount());
        staff.setStatus(StaffStatus.IDLE);
        staff.setBlockedFlag(Boolean.FALSE);
        staff.setBlockedReason(null);
        staff.setHireDate(LocalDate.now().minusYears(seed.yearsOfExperience()));
        staff.setIntro(seed.intro());
    }

    private void seedStaffProfile(Long userId) {
        if (staffProfileRepository.existsByUserId(userId)) {
            return;
        }
        StaffProfile profile = new StaffProfile();
        profile.setUserId(userId);
        profile.setIdentityVerified(Boolean.TRUE);
        profile.setQualificationVerified(Boolean.TRUE);
        staffProfileRepository.save(profile);
    }

    /** 排名得分：等级与分项明细同 StaffScoreCalculator 输出结构，便于管理端直接查看。 */
    private void seedStaffScore(Long userId, StaffSeed seed) {
        if (staffScoreRepository.existsByUserId(userId)) {
            return;
        }
        StaffScore score = new StaffScore();
        score.setUserId(userId);
        score.setScore(seed.score());
        score.setLevel(seed.level());
        score.setFrozen(Boolean.FALSE);
        score.setDetailJson(String.format(Locale.ROOT,
                "{\"bayesRating\":%s,\"ratingScore\":%s,\"volumeScore\":%s,\"qualificationScore\":100.00,"
                        + "\"cancellationScore\":100.00,\"reportScore\":100.00,\"completedOrders\":%d,"
                        + "\"cancelledOrders\":0,\"cancellationRate\":0.00,\"cancellationPenalty\":0.00,"
                        + "\"reportCount\":0,\"reportRate\":0.00,\"reportPenalty\":0.00,\"rawScore\":%s}",
                seed.rating(), seed.ratingScore(), seed.volumeScore(), seed.servedCount(), seed.score()));
        staffScoreRepository.save(score);
    }

    /** 按状态补齐时间线字段，让 5 种状态的数据都自洽。 */
    private void applyStatusTimeline(ServiceOrder order, OrderStatus status,
                                     LocalDateTime serviceStart, LocalDateTime now) {
        switch (status) {
            case CONFIRMED -> {
                order.setStaffId(null);
                order.setAcceptedAt(serviceStart.minusDays(1));
            }
            case COMPLETED -> {
                order.setAcceptedAt(serviceStart.minusDays(2));
                order.setCompletedAt(serviceStart.plusHours(3));
            }
            case CANCELLED -> {
                order.setCancelledAt(now.minusDays(1));
                order.setCancelledBy(OperatorType.USER);
                order.setCancelReason("客户行程变更（种子数据）");
                order.setCancelFeeFen(0);
            }
            case REJECTED -> {
                order.setCancelledAt(now.minusDays(1));
                order.setCancelledBy(OperatorType.STAFF);
                order.setCancelReason("服务人员当日已排满（种子数据）");
            }
            case PENDING_CONFIRM -> {
                // 待确认：无接单/取消时间
            }
        }
    }

    // ------------------------------------------------------------------
    // 种子数据定义（10 个分类 × 5 个项目）
    // ------------------------------------------------------------------

    private static ItemSeed item(String name, String summary, int priceFen, String unit, int durationMinutes) {
        return new ItemSeed(name, summary, priceFen, unit, durationMinutes);
    }

    private record CategorySeed(String name, int sortOrder, List<ItemSeed> items) {
    }

    private record ItemSeed(String name, String summary, int priceFen, String unit, int durationMinutes) {
    }

    private record SeedAccounts(List<SysUser> customers, List<SysUser> staff, SysUser admin, SysUser root) {
    }

    private record StaffSeed(String username, String phone, String name, Gender gender, String serviceType,
                             int yearsOfExperience, BigDecimal rating, int servedCount, String intro,
                             BigDecimal score, ScoreLevel level,
                             BigDecimal ratingScore, BigDecimal volumeScore) {
    }

    /** 5 名虚构服务人员：账号 staff01 - staff05，密码与其它测试账号一致。 */
    private static final List<StaffSeed> STAFF_SEEDS = List.of(
            new StaffSeed("staff01", "13800000101", "王秀兰", Gender.FEMALE, "日常保洁,深度保洁", 6,
                    new BigDecimal("4.92"), 218, "八年家政经验，擅长日常保洁与深度清洁，服务细致耐心。",
                    new BigDecimal("92.40"), ScoreLevel.EXCELLENT, new BigDecimal("4.90"), new BigDecimal("96.00")),
            new StaffSeed("staff02", "13800000102", "李国强", Gender.MALE, "家电清洗,家电维修", 8,
                    new BigDecimal("4.85"), 305, "持证家电维修技师，擅长空调、洗衣机、油烟机清洗与检修。",
                    new BigDecimal("88.60"), ScoreLevel.EXCELLENT, new BigDecimal("4.82"), new BigDecimal("100.00")),
            new StaffSeed("staff03", "13800000103", "赵敏", Gender.FEMALE, "母婴护理,烹饪保姆", 4,
                    new BigDecimal("4.78"), 96, "持母婴护理证，擅长月子餐与婴幼儿日常照护。",
                    new BigDecimal("82.75"), ScoreLevel.GOOD, new BigDecimal("4.75"), new BigDecimal("80.00")),
            new StaffSeed("staff04", "13800000104", "陈志远", Gender.MALE, "搬家搬运,管道疏通", 3,
                    new BigDecimal("4.55"), 64, "搬家与管道疏通经验丰富，工具齐全，准时上门。",
                    new BigDecimal("74.30"), ScoreLevel.GOOD, new BigDecimal("4.50"), new BigDecimal("70.00")),
            new StaffSeed("staff05", "13800000105", "周小慧", Gender.FEMALE, "养老陪护,烹饪保姆", 2,
                    new BigDecimal("4.20"), 18, "新入驻服务人员，擅长老人陪护与家常菜烹饪。",
                    new BigDecimal("66.90"), ScoreLevel.PASS, new BigDecimal("4.10"), new BigDecimal("45.00")));

    private record PermissionSeed(String code, String name, String module, String type, String description) {
    }

    private static PermissionSeed perm(String code, String name, String type, String description) {
        return new PermissionSeed(code, name, code.substring(0, code.indexOf(':')), type, description);
    }

    /**
     * 管理员（ADMIN）授权清单，对应 docs/04-权限.md 第二节 2.3 的 15 项运营权限。
     * 交易类权限（下单、支付、改约、取消本人订单等）永不授予管理员与超级管理员。
     */
    private static final List<String> ADMIN_PERMISSION_CODES = List.of(
            "staff_application:view",
            "staff_application:review",
            "staff:manage",
            "item:create",
            "item:update",
            "item:status",
            "item:delete",
            "order:view_all",
            "order:confirm_any",
            "order:reject_any",
            "order:assign",
            "order:cancel_any",
            "order:complete_any",
            "refund:create",
            "refund:view",
            "evaluation:report_handle",
            "complaint:view",
            "complaint:handle",
            "platform:config");

    /** 权限字典，与 docs/04-权限.md 第一节的 39 个权限点逐条一致。 */
    private static final List<PermissionSeed> PERMISSION_SEEDS = List.of(
            perm("auth:register", "注册账号", "操作", "匿名注册普通用户账号，只能创建 USER"),
            perm("auth:login", "登录换取 Token", "操作", "匿名校验凭证并签发 Token"),
            perm("auth:logout", "退出登录", "操作", "使当前 Token 失效"),
            perm("account:view_self", "查看本人账号", "菜单", "查看本人账号基本信息与角色"),
            perm("account:view_all", "查看管理员账号", "菜单", "查看管理员账号列表与权限概览"),
            perm("account:create_admin", "创建管理员账号", "操作", "创建 ADMIN 账号"),
            perm("account:grant_permission", "分配管理员权限", "操作", "覆盖式设置管理员的权限点集合"),
            perm("catalog:view", "浏览服务目录", "菜单", "浏览启用分类与上架项目及价格"),
            perm("staff:view_public", "浏览公开人员", "菜单", "浏览审核通过且已公开的服务人员信息"),
            perm("order:create", "创建订单", "操作", "下单预约；管理员与超级管理员禁止"),
            perm("order:view_own", "查看本人订单", "菜单", "查看本人相关订单列表与详情"),
            perm("order:reschedule", "改约", "操作", "修改本人订单上门时间"),
            perm("order:cancel_quote", "取消扣费试算", "菜单", "查看本人订单取消扣费规则与预计退款"),
            perm("order:cancel_own", "取消本人订单", "操作", "取消本人订单并按规则扣费"),
            perm("payment:create", "发起支付", "操作", "对本人已确认订单发起支付；管理员与超级管理员禁止"),
            perm("payment:view_own", "查询支付结果", "菜单", "查询本人订单支付状态与金额"),
            perm("payment:callback", "支付渠道回调", "操作", "接收第三方服务端回调，必须验签且幂等"),
            perm("staff:view_own", "查看本人人员档案", "菜单", "查看本人服务人员档案与被指派订单"),
            perm("order:confirm_own", "服务人员确认接单", "操作", "被指派服务人员确认接单"),
            perm("order:reject_assigned", "服务人员拒绝订单", "操作", "被指派服务人员拒绝订单，理由必填"),
            perm("order:complete_own", "确认服务完成", "操作", "订单客户或被指派人员确认完成"),
            perm("evaluation:report", "举报评价", "操作", "被评价服务人员对恶意或虚假评价发起举报"),
            perm("evaluation:report_handle", "处理评价举报", "操作", "管理员标记评价举报成立或不成立"),
            perm("staff_application:view", "查看入驻申请", "菜单", "分页与详情查看入驻申请及资质"),
            perm("staff_application:review", "审核入驻申请", "操作", "通过、驳回及批量审核入驻申请"),
            perm("staff:manage", "管理服务人员档案", "操作", "新增、修改、删除服务人员档案，并校验关联账号唯一"),
            perm("item:create", "新增服务项目", "操作", "新增服务项目，默认上架"),
            perm("item:update", "修改服务项目", "操作", "修改服务项目，含调价"),
            perm("item:status", "上下架服务项目", "操作", "上架或下架服务项目"),
            perm("item:delete", "删除服务项目", "操作", "删除无关联订单或预约的服务项目"),
            perm("order:view_all", "查看全部订单", "菜单", "检索并查看全部订单及详情"),
            perm("order:confirm_any", "管理员确认接单", "操作", "管理员代为确认订单接单"),
            perm("order:reject_any", "管理员拒绝订单", "操作", "管理员拒绝订单，理由必填"),
            perm("order:assign", "改派订单", "操作", "改派订单服务人员并同步人员状态"),
            perm("order:cancel_any", "管理员取消订单", "操作", "管理员取消订单并按规则扣费"),
            perm("order:complete_any", "管理员确认完成", "操作", "管理员确认订单服务完成"),
            perm("refund:create", "发起退款", "操作", "对订单发起退款并生成退款单"),
            perm("refund:view", "查询退款记录", "菜单", "查询订单退款状态与结果"),
            perm("complaint:view", "查看投诉工单", "菜单", "分页查看投诉工单与处理结果"),
            perm("complaint:handle", "处理投诉工单", "操作", "填写解决方案与补偿方式并标记处理结果"),
            perm("ranking:config", "修改排名权重", "操作", "调整服务人员五维度排名权重并触发全量重算"),
            perm("platform:config", "修改平台参数", "操作",
                    "调整抽成比例、结算周期、可约时段粒度、订单超时等平台参数并写审计日志"),
            perm("audit:view", "查看审计日志", "菜单", "分页与详情查看审计日志，只读"));

    private static final List<CategorySeed> CATEGORY_SEEDS = List.of(
            new CategorySeed("日常保洁", 1, List.of(
                    item("标准保洁 2 小时", "两小时标准保洁，适合日常维护", 12900, "次", 120),
                    item("标准保洁 4 小时", "四小时标准保洁，适合三居室", 23900, "次", 240),
                    item("玻璃门窗清洁", "内外玻璃与窗框除尘除渍", 8900, "次", 90),
                    item("厨房油污清洁", "灶台、油烟罩、瓷砖重油清理", 15900, "次", 120),
                    item("卫生间深度除垢", "洁具除垢、缝隙刷洗、消毒", 13900, "次", 90))),
            new CategorySeed("深度保洁", 2, List.of(
                    item("全屋深度保洁", "全屋无死角深度清洁", 39900, "次", 240),
                    item("沙发地毯清洗", "抽洗机清洗，去渍除菌", 25900, "件", 120),
                    item("床垫除螨护理", "高温除螨与深层吸尘", 19900, "件", 90),
                    item("窗帘拆洗安装", "拆装、清洗、熨烫、复位", 15900, "件", 60),
                    item("家电表面除尘", "家电外壳与摆件表面清洁", 9900, "次", 60))),
            new CategorySeed("开荒保洁", 3, List.of(
                    item("新房开荒保洁", "装修后全屋开荒，含铲胶除漆", 69900, "次", 480),
                    item("装修后除甲醛", "药剂治理与复检", 59900, "次", 180),
                    item("水泥残渣清理", "地面墙面残留建材清理", 45900, "次", 240),
                    item("玻璃胶痕清除", "窗框与玻璃胶渍清除", 29900, "次", 120),
                    item("地面抛光打蜡", "石材/地砖抛光与养护", 35900, "平方米", 180))),
            new CategorySeed("家电清洗", 4, List.of(
                    item("空调挂机清洗", "滤网、蒸发器深度清洗", 12900, "次", 60),
                    item("空调柜机清洗", "柜机拆洗与消毒", 18900, "次", 90),
                    item("洗衣机筒清洁", "内筒拆洗与除菌", 10900, "次", 60),
                    item("油烟机清洗", "风轮、油杯、外壳清洗", 13900, "次", 90),
                    item("冰箱除味清洁", "内胆清洁与除味", 9900, "次", 60))),
            new CategorySeed("家电维修", 5, List.of(
                    item("空调不制冷检修", "检漏、加氟、电路排查", 15900, "次", 60),
                    item("洗衣机不排水检修", "排水泵与管路疏通更换", 13900, "次", 60),
                    item("冰箱不制冷检修", "压缩机与温控排查", 19900, "次", 90),
                    item("热水器打不着火检修", "点火系统与气路排查", 12900, "次", 60),
                    item("燃气灶打火故障检修", "点火针与阀体维修", 9900, "次", 45))),
            new CategorySeed("管道疏通", 6, List.of(
                    item("厨房下水疏通", "油垢堵塞疏通", 12900, "次", 60),
                    item("卫生间地漏疏通", "毛发堵塞疏通", 10900, "次", 45),
                    item("马桶堵塞疏通", "硬物/纸巾堵塞处理", 15900, "次", 60),
                    item("管道高压清洗", "高压水车清洗主管道", 25900, "次", 90),
                    item("化粪池清理", "抽运与现场清理", 39900, "次", 120))),
            new CategorySeed("母婴护理", 7, List.of(
                    item("月嫂上门 24 小时", "新生儿与产妇全天照护", 99900, "天", 1440),
                    item("育儿嫂上门", "婴幼儿日常照护与辅食", 69900, "天", 1440),
                    item("产后康复护理", "形体恢复与按摩护理", 29900, "次", 90),
                    item("婴儿抚触按摩", "专业抚触与被动操", 12900, "次", 45),
                    item("母婴房消毒", "房间净化与物品消毒", 19900, "次", 60))),
            new CategorySeed("养老陪护", 8, List.of(
                    item("老人日常陪护", "起居照料与陪伴", 39900, "天", 480),
                    item("失能老人护理", "翻身、喂食、清洁照护", 59900, "天", 720),
                    item("医院陪诊", "挂号取药与全程陪同", 19900, "次", 240),
                    item("居家康复训练", "康复师上门指导训练", 25900, "次", 60),
                    item("助浴服务", "上门助浴与安全看护", 29900, "次", 90))),
            new CategorySeed("烹饪保姆", 9, List.of(
                    item("家常菜烹饪", "四菜一汤，含采买", 12900, "次", 120),
                    item("月子餐制作", "三餐三点营养搭配", 19900, "天", 180),
                    item("老人营养餐", "低盐低脂软食制作", 14900, "次", 120),
                    item("一周膳食规划", "营养方案与食谱定制", 9900, "次", 60),
                    item("年节宴客备餐", "多人宴客菜单设计与制作", 39900, "次", 240))),
            new CategorySeed("搬家搬运", 10, List.of(
                    item("小件搬家", "面包车一车次，含搬运", 29900, "次", 120),
                    item("整屋搬家", "三居室整屋打包搬运", 89900, "次", 300),
                    item("家具拆装", "床、柜、桌拆装复位", 15900, "件", 60),
                    item("钢琴搬运", "专业抬运与固定", 49900, "次", 120),
                    item("仓库临时寄存", "按月寄存，含进出库", 19900, "月", 0))));
}
