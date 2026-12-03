package com.homeservice.support;

import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.Staff;
import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.SysUserPermission;
import com.homeservice.entity.SysUserPermissionId;
import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 服务项目发布审核测试夹具：两名服务人员、管理员、普通用户、分类与各状态项目。
 * 只在 test profile 生效，配合测试类上的 {@code @Transactional} 自动回滚。
 */
@Component
@Profile("test")
@RequiredArgsConstructor
public class ItemWorkflowMockDataInitializer {

    private static final String RAW_PASSWORD = "Test@1234";

    private final SysUserRepository userRepository;
    private final StaffRepository staffRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final ServiceItemRepository itemRepository;
    private final SysPermissionRepository permissionRepository;
    private final SysUserPermissionRepository userPermissionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public Fixtures initialize() {
        String suffix = String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));
        String keyword = "ITW" + suffix;

        ServiceCategory category = new ServiceCategory();
        category.setName("发布审核测试分类-" + suffix);
        category.setSortOrder(0);
        category.setEnabled(true);
        category = categoryRepository.save(category);

        SysUser staffUser1 = createUser("136" + suffix, "服务人员一", UserRole.STAFF);
        Staff staff1 = createStaff(staffUser1, "服务人员一", "保洁");
        SysUser staffUser2 = createUser("135" + suffix, "服务人员二", UserRole.STAFF);
        createStaff(staffUser2, "服务人员二", "维修");
        SysUser admin = createUser("134" + suffix, "审核管理员", UserRole.ADMIN);
        grantItemStatus(admin);
        SysUser user = createUser("133" + suffix, "普通用户", UserRole.USER);

        ServiceItem draft = createItem(category, keyword + "-草稿", ServiceItemStatus.DRAFT, staff1, null);
        ServiceItem pending = createItem(category, keyword + "-待审", ServiceItemStatus.PENDING_REVIEW, staff1,
                LocalDateTime.now().minusMinutes(5));
        ServiceItem rejected = createItem(category, keyword + "-驳回", ServiceItemStatus.REJECTED, staff1, null);
        rejected.setRejectReason("资料不完整");
        rejected = itemRepository.save(rejected);
        ServiceItem onSaleOld = createItem(category, keyword + "-上架一", ServiceItemStatus.ON_SALE, staff1, null);
        ServiceItem onSaleNew = createItem(category, keyword + "-上架二", ServiceItemStatus.ON_SALE, staff1, null);
        ServiceItem offShelf = createItem(category, keyword + "-下架", ServiceItemStatus.OFF_SHELF, staff1, null);

        return new Fixtures(keyword, category, staffUser1, staffUser2, admin, user,
                draft, pending, rejected, onSaleOld, onSaleNew, offShelf,
                token(staffUser1), token(staffUser2), token(admin), token(user));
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

    private Staff createStaff(SysUser user, String name, String serviceType) {
        Staff staff = new Staff();
        staff.setUserId(user.getId());
        staff.setName(name);
        staff.setGender(Gender.UNKNOWN);
        staff.setPhone(user.getPhone());
        staff.setServiceType(serviceType);
        staff.setStatus(StaffStatus.IDLE);
        staff.setBlockedFlag(Boolean.FALSE);
        staff.setServedCount(0);
        return staffRepository.save(staff);
    }

    private void grantItemStatus(SysUser admin) {
        SysPermission permission = permissionRepository.findByCode("item:status").orElseGet(() -> {
            SysPermission created = new SysPermission();
            created.setCode("item:status");
            created.setName("服务项目上下架");
            created.setModule("item");
            created.setType("操作");
            return permissionRepository.save(created);
        });
        SysUserPermission grant = new SysUserPermission();
        grant.setId(new SysUserPermissionId(admin.getId(), permission.getId()));
        grant.setGrantedBy(admin.getId());
        userPermissionRepository.save(grant);
    }

    private ServiceItem createItem(ServiceCategory category, String name, ServiceItemStatus status,
                                   Staff owner, LocalDateTime submittedAt) {
        ServiceItem item = new ServiceItem();
        item.setCategoryId(category.getId());
        item.setName(name);
        item.setSummary(name + " 的测试卖点");
        item.setPriceFen(10000);
        item.setUnit("次");
        item.setStatus(status);
        item.setOwnerStaffId(owner.getId());
        item.setSubmittedAt(submittedAt);
        item.setSalesCount(0);
        return itemRepository.save(item);
    }

    private String token(SysUser user) {
        return jwtService.issue(user.getId(), user.getPhone(), user.getRole()).token();
    }

    /** 一组测试夹具。 */
    public record Fixtures(
            String keyword,
            ServiceCategory category,
            SysUser staffUser1,
            SysUser staffUser2,
            SysUser admin,
            SysUser user,
            ServiceItem draft,
            ServiceItem pending,
            ServiceItem rejected,
            ServiceItem onSaleOld,
            ServiceItem onSaleNew,
            ServiceItem offShelf,
            String tokenStaff1,
            String tokenStaff2,
            String tokenAdmin,
            String tokenUser
    ) {
    }
}
