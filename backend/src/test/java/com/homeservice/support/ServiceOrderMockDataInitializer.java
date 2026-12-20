package com.homeservice.support;

import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffSchedule;
import com.homeservice.entity.StaffServiceCategory;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScheduleRepository;
import com.homeservice.repository.StaffServiceCategoryRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 订单接口测试夹具：上架/下架项目、两名客户、两名服务人员与管理员。 */
@Component
@Profile("test")
@RequiredArgsConstructor
public class ServiceOrderMockDataInitializer {

    private static final String RAW_PASSWORD = "Test@1234";

    private final SysUserRepository userRepository;
    private final StaffRepository staffRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final ServiceItemRepository itemRepository;
    private final StaffServiceCategoryRepository staffServiceCategoryRepository;
    private final StaffScheduleRepository scheduleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public Fixtures initialize() {
        String suffix = String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));

        ServiceCategory category = new ServiceCategory();
        category.setName("订单测试分类-" + suffix);
        category.setSortOrder(0);
        category.setEnabled(true);
        category = categoryRepository.save(category);

        ServiceItem onSale = createItem(category, "订单测试项目-" + suffix, ServiceItemStatus.ON_SALE);
        ServiceItem offShelf = createItem(category, "下架项目-" + suffix, ServiceItemStatus.OFF_SHELF);

        SysUser customer1 = createUser("137" + suffix, "客户一", UserRole.USER);
        SysUser customer2 = createUser("138" + suffix, "客户二", UserRole.USER);
        SysUser staffUser1 = createUser("139" + suffix, "服务人员一", UserRole.STAFF);
        Staff staff1 = createStaff(staffUser1, "服务人员一", category);
        SysUser staffUser2 = createUser("131" + suffix, "服务人员二", UserRole.STAFF);
        Staff staff2 = createStaff(staffUser2, "服务人员二", category);
        SysUser admin = createUser("132" + suffix, "订单管理员", UserRole.ADMIN);
        createDefaultSchedules(staff1);
        createDefaultSchedules(staff2);

        return new Fixtures(category, onSale, offShelf, customer1, customer2, staffUser1, staffUser2, admin,
                staff1, staff2, token(customer1), token(customer2), token(staffUser1), token(staffUser2),
                token(admin));
    }

    public LocalDateTime futureSlot() {
        return LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);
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

    private Staff createStaff(SysUser user, String name, ServiceCategory category) {
        Staff staff = new Staff();
        staff.setUserId(user.getId());
        staff.setName(name);
        staff.setGender(Gender.UNKNOWN);
        staff.setPhone(user.getPhone());
        staff.setServiceType("保洁");
        staff.setStatus(StaffStatus.IDLE);
        staff.setBlockedFlag(Boolean.FALSE);
        staff.setServedCount(0);
        staff = staffRepository.save(staff);
        StaffServiceCategory mapping = new StaffServiceCategory();
        mapping.setStaffId(staff.getId());
        mapping.setCategoryId(category.getId());
        staffServiceCategoryRepository.save(mapping);
        return staff;
    }

    /** 客户下单要求所选人员当天有排班窗口，夹具为人员预置未来 15 天的全天班次。 */
    private void createDefaultSchedules(Staff staff) {
        LocalDate today = LocalDate.now();
        for (int day = 0; day <= 15; day++) {
            LocalDate workDate = today.plusDays(day);
            saveSchedule(staff, workDate, LocalTime.of(0, 0), LocalTime.of(12, 0));
            saveSchedule(staff, workDate, LocalTime.of(12, 0), LocalTime.of(23, 30));
        }
    }

    private void saveSchedule(Staff staff, LocalDate workDate, LocalTime start, LocalTime end) {
        StaffSchedule schedule = new StaffSchedule();
        schedule.setStaffId(staff.getId());
        schedule.setWorkDate(workDate);
        schedule.setStartTime(start);
        schedule.setEndTime(end);
        scheduleRepository.save(schedule);
    }

    private ServiceItem createItem(ServiceCategory category, String name, ServiceItemStatus status) {
        ServiceItem item = new ServiceItem();
        item.setCategoryId(category.getId());
        item.setName(name);
        item.setSummary(name + " 的测试卖点");
        item.setPriceFen(10000);
        item.setUnit("次");
        item.setDurationMinutes(60);
        item.setStatus(status);
        item.setSalesCount(0);
        return itemRepository.save(item);
    }

    private String token(SysUser user) {
        return jwtService.issue(user.getId(), user.getPhone(), user.getRole()).token();
    }

    public record Fixtures(
            ServiceCategory category,
            ServiceItem onSale,
            ServiceItem offShelf,
            SysUser customer1,
            SysUser customer2,
            SysUser staffUser1,
            SysUser staffUser2,
            SysUser admin,
            Staff staff1,
            Staff staff2,
            String tokenCustomer1,
            String tokenCustomer2,
            String tokenStaff1,
            String tokenStaff2,
            String tokenAdmin
    ) {
    }
}
