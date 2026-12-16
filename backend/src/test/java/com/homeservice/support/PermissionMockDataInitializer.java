package com.homeservice.support;

import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 权限集成测试的 Mock 数据初始化器。
 *
 * <p>只在 {@code test} profile 生效；每次调用生成一组隔离的账号、分类、项目、订单与 Token，
 * 配合测试类上的 {@code @Transactional} 在用例结束后自动回滚，不污染测试库。</p>
 */
@Component
@Profile("test")
@RequiredArgsConstructor
public class PermissionMockDataInitializer {

    private static final String RAW_PASSWORD = "Test@1234";
    private static final LocalDateTime FUTURE = LocalDateTime.now().plusDays(3).withNano(0);

    private final SysUserRepository userRepository;
    private final SysPermissionRepository permissionRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final ServiceItemRepository itemRepository;
    private final ServiceOrderRepository orderRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /**
     * 初始化一组可直接用于越权测试的数据。
     *
     * <p>手机号基于纳秒生成，避免重复运行或并行执行时撞唯一索引。</p>
     */
    public Fixtures initialize() {
        String suffix = String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));
        SysUser userA = createUser("137" + suffix, "用户A", UserRole.USER);
        SysUser userB = createUser("138" + suffix, "用户B", UserRole.USER);
        SysUser admin = createUser("139" + suffix, "管理员", UserRole.ADMIN);
        SysUser staff = createUser("136" + suffix, "服务人员", UserRole.STAFF);
        SysUser superAdmin = createUser("135" + suffix, "超级管理员", UserRole.SUPER_ADMIN);
        ensurePermission("ranking:config", "修改排名权重", "CONFIG", "操作");

        ServiceCategory category = new ServiceCategory();
        category.setName("集成测试分类-" + suffix);
        category.setSortOrder(0);
        category.setEnabled(true);
        category = categoryRepository.save(category);

        ServiceItem item = new ServiceItem();
        item.setCategoryId(category.getId());
        item.setName("集成测试服务-" + suffix);
        item.setPriceFen(10000);
        item.setUnit("次");
        item.setStatus(ServiceItemStatus.ON_SALE);
        item.setSalesCount(0);
        item = itemRepository.save(item);

        ServiceOrder orderOfB = new ServiceOrder();
        orderOfB.setOrderNo("IT-" + System.nanoTime());
        orderOfB.setUserId(userB.getId());
        orderOfB.setItemId(item.getId());
        orderOfB.setContactName("用户B");
        orderOfB.setContactPhone(userB.getPhone());
        orderOfB.setAddressText("集成测试地址");
        orderOfB.setItemNameSnapshot(item.getName());
        orderOfB.setUnitPriceFen(item.getPriceFen());
        orderOfB.setQuantity(1);
        orderOfB.setTotalAmountFen((long) item.getPriceFen());
        orderOfB.setStatus(OrderStatus.PENDING_CONFIRM);
        orderOfB.setServiceStartAt(FUTURE);
        orderOfB.setCancelFeeFen(0);
        orderOfB.setRefundedFen(0L);
        orderOfB = orderRepository.save(orderOfB);

        return new Fixtures(
                userA, userB, admin, staff, superAdmin, item, orderOfB,
                jwtService.issue(userA.getId(), userA.getPhone(), UserRole.USER).token(),
                jwtService.issue(admin.getId(), admin.getPhone(), UserRole.ADMIN).token(),
                jwtService.issue(staff.getId(), staff.getPhone(), UserRole.STAFF).token(),
                jwtService.issue(superAdmin.getId(), superAdmin.getPhone(), UserRole.SUPER_ADMIN).token());
    }

    private SysUser createUser(String phone, String nickname, UserRole role) {
        SysUser user = new SysUser();
        user.setPhone(phone);
        user.setNickname(nickname);
        user.setPassword(passwordEncoder.encode(RAW_PASSWORD));
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setSessionVersion(0L);
        return userRepository.save(user);
    }

    /** 确保测试所需的权限点存在；已存在则跳过，避免唯一键冲突。 */
    private void ensurePermission(String code, String name, String module, String type) {
        if (permissionRepository.findByCode(code).isPresent()) {
            return;
        }
        SysPermission permission = new SysPermission();
        permission.setCode(code);
        permission.setName(name);
        permission.setModule(module);
        permission.setType(type);
        permission.setDescription(name);
        permissionRepository.save(permission);
    }

    /** 一组测试夹具：用户 A/B、管理员、服务人员、超级管理员、服务项目、B 的订单及对应 Token。 */
    public record Fixtures(
            SysUser userA,
            SysUser userB,
            SysUser admin,
            SysUser staff,
            SysUser superAdmin,
            ServiceItem item,
            ServiceOrder orderOfB,
            String tokenA,
            String tokenAdmin,
            String tokenStaff,
            String tokenSuperAdmin
    ) {
    }
}
