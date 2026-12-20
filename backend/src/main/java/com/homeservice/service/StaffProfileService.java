package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.StaffProfileUpdateRequest;
import com.homeservice.dto.response.StaffProfileResponse;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffProfile;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.StaffProfileRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 服务人员认证档案：服务人员自查，管理员查询与核验。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffProfileService {

    private final StaffProfileRepository profileRepository;
    private final StaffRepository staffRepository;
    private final StaffScoreService staffScoreService;
    private final AuditLogService auditLogService;

    /** 服务人员查看自己的认证档案；未认证时返回默认未认证状态。 */
    public StaffProfileResponse getMine(AuthUser operator) {
        Staff staff = requireStaff(operator);
        StaffProfile profile = profileRepository.findByUserId(operator.id()).orElse(null);
        return StaffProfileResponse.of(staff, profile);
    }

    /** 管理端分页查询认证档案。 */
    public PageResult<StaffProfileResponse> list(Boolean identityVerified, Boolean qualificationVerified,
                                                 String keyword, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<StaffProfile> profiles = profileRepository.search(identityVerified, qualificationVerified,
                blankToNull(keyword), pageable);
        Map<Long, Staff> staffMap = loadStaff(profiles.getContent());
        return PageResult.from(profiles, profile -> StaffProfileResponse.of(staffMap.get(profile.getUserId()), profile));
    }

    public StaffProfileResponse get(Long userId) {
        Staff staff = findStaff(userId);
        StaffProfile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new BizException(40400, "认证档案不存在", HttpStatus.NOT_FOUND));
        return StaffProfileResponse.of(staff, profile);
    }

    /** 管理员新增或更新认证状态；已存在则更新，不产生重复行。 */
    @Transactional
    public StaffProfileResponse update(Long userId, StaffProfileUpdateRequest request, AuthUser operator) {
        Staff staff = findStaff(userId);
        StaffProfile profile = profileRepository.findByUserId(userId).orElseGet(() -> {
            StaffProfile created = new StaffProfile();
            created.setUserId(userId);
            return created;
        });
        profile.setIdentityVerified(request.identityVerified());
        profile.setQualificationVerified(request.qualificationVerified());
        profileRepository.save(profile);

        auditLogService.record(operator, "STAFF", "AUDIT", "STAFF_PROFILE", userId,
                "身份认证=" + request.identityVerified() + "，资质认证=" + request.qualificationVerified());
        // 资质核验结果直接影响排名资质分，变更后立即重算（冻结人员由重算逻辑自动跳过）
        staffScoreService.recalculate(userId, "管理员更新认证档案");
        return StaffProfileResponse.of(staff, profile);
    }

    private Staff requireStaff(AuthUser operator) {
        if (operator.role() != UserRole.STAFF) {
            throw new BizException(1003, "没有访问权限", HttpStatus.FORBIDDEN);
        }
        return findStaff(operator.id());
    }

    private Staff findStaff(Long userId) {
        return staffRepository.findByUserId(userId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
    }

    private Map<Long, Staff> loadStaff(Collection<StaffProfile> profiles) {
        List<Long> userIds = profiles.stream().map(StaffProfile::getUserId).distinct().toList();
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return staffRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(Staff::getUserId, staff -> staff));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
