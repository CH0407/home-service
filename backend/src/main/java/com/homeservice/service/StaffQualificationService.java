package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffServiceCategory;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffServiceCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** 服务人员技能与服务分类的标准化绑定、接单校验和到期停单。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffQualificationService {

    private final StaffServiceCategoryRepository mappingRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final StaffRepository staffRepository;
    private final NotificationService notificationService;

    /** 按申请填写的服务类型统计可匹配的服务分类数量（审核前预校验，避免通过后无法接单）。 */
    public int countMatchedCategories(String serviceType) {
        List<ServiceCategory> categories = categoryRepository.findAll();
        int matched = 0;
        for (ServiceCategory category : categories) {
            if (matches(serviceType, category.getName())) {
                matched++;
            }
        }
        return matched;
    }

    /**
     * 绑定/续期服务分类资质：已存在的绑定更新有效期，不产生重复行。
     *
     * @return 成功绑定或续期的分类数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int bindFromApplication(Staff staff, String serviceType, LocalDate expiresAt) {
        List<ServiceCategory> categories = categoryRepository.findAll();
        int bound = 0;
        for (ServiceCategory category : categories) {
            if (!matches(serviceType, category.getName())) {
                continue;
            }
            StaffServiceCategory mapping = mappingRepository
                    .findByStaffIdAndCategoryId(staff.getId(), category.getId())
                    .orElseGet(() -> {
                        StaffServiceCategory created = new StaffServiceCategory();
                        created.setStaffId(staff.getId());
                        created.setCategoryId(category.getId());
                        return created;
                    });
            mapping.setCredentialExpireAt(expiresAt);
            mappingRepository.save(mapping);
            bound++;
        }
        return bound;
    }

    public void requireSupports(Long staffId, Long categoryId) {
        if (categoryId == null || !mappingRepository
                .existsByStaffIdAndCategoryIdAndCredentialExpireAtNullOrCredentialExpireAtGreaterThanEqual(
                        staffId, categoryId, LocalDate.now())) {
            throw new BizException(1003, "服务人员不具备该服务分类的有效资质", HttpStatus.FORBIDDEN);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public int suspendExpiredStaff() {
        List<StaffServiceCategory> expired = mappingRepository
                .findByCredentialExpireAtBefore(LocalDate.now());
        int count = 0;
        for (StaffServiceCategory mapping : expired) {
            Staff staff = staffRepository.findById(mapping.getStaffId()).orElse(null);
            if (staff == null || Boolean.TRUE.equals(staff.getBlockedFlag())) {
                continue;
            }
            staff.setBlockedFlag(true);
            staff.setBlockedReason("服务资质已到期，需重新提交审核");
            staffRepository.save(staff);
            notificationService.send(staff.getUserId(), "服务资质已到期",
                    "你的服务资质已到期，平台已暂停新订单邀请，请更新材料并重新审核。",
                    com.homeservice.entity.enums.NotificationType.SYSTEM,
                    com.homeservice.entity.enums.NotificationRelatedType.APPLICATION, null);
            count++;
        }
        return count;
    }

    private boolean matches(String serviceType, String categoryName) {
        if (serviceType == null || categoryName == null) {
            return false;
        }
        String normalized = serviceType.trim().replace('，', ',')
                .replace('、', ',').replace('/', ',').replace(';', ',').replace('；', ',');
        String target = categoryName.trim();
        if (target.isEmpty()) {
            return false;
        }
        if (normalized.contains(target)) {
            return true;
        }
        for (String token : normalized.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty() && (trimmed.equals(target) || trimmed.contains(target) || target.contains(trimmed))) {
                return true;
            }
        }
        return normalized.contains("保洁") && target.contains("保洁")
                || normalized.contains("家电") && target.contains("家电");
    }
}
