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

    @Transactional(rollbackFor = Exception.class)
    public void bindFromApplication(Staff staff, String serviceType, LocalDate expiresAt) {
        List<ServiceCategory> categories = categoryRepository.findAll();
        for (ServiceCategory category : categories) {
            if (matches(serviceType, category.getName())
                    && !mappingRepository.existsByStaffIdAndCategoryId(staff.getId(), category.getId())) {
                StaffServiceCategory mapping = new StaffServiceCategory();
                mapping.setStaffId(staff.getId());
                mapping.setCategoryId(category.getId());
                mapping.setCredentialExpireAt(expiresAt);
                mappingRepository.save(mapping);
            }
        }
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
        String normalized = serviceType.replace('，', ',');
        if (normalized.contains(categoryName)) {
            return true;
        }
        return normalized.contains("保洁") && categoryName.contains("保洁")
                || normalized.contains("家电") && categoryName.contains("家电");
    }
}
