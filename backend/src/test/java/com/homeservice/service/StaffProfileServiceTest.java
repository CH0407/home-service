package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.StaffProfileUpdateRequest;
import com.homeservice.dto.response.StaffProfileResponse;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffProfile;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.StaffProfileRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffProfileServiceTest {

    @Mock
    private StaffProfileRepository profileRepository;
    @Mock
    private StaffRepository staffRepository;
    @Mock
    private StaffScoreService staffScoreService;
    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private StaffProfileService staffProfileService;

    @Test
    @DisplayName("getMine：服务人员查看档案，未建档返回默认未认证")
    void getMineShouldReturnDefaultWhenNoProfile() {
        AuthUser operator = new AuthUser(5L, "staff", UserRole.STAFF, "jti", Instant.now());
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(profileRepository.findByUserId(5L)).thenReturn(Optional.empty());

        StaffProfileResponse response = staffProfileService.getMine(operator);

        assertThat(response.userId()).isEqualTo(5L);
        assertThat(response.identityVerified()).isFalse();
        assertThat(response.qualificationVerified()).isFalse();
    }

    @Test
    @DisplayName("getMine：非服务人员返回 1003")
    void getMineShouldRejectNonStaff() {
        AuthUser operator = new AuthUser(5L, "user", UserRole.USER, "jti", Instant.now());
        assertThatThrownBy(() -> staffProfileService.getMine(operator))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(1003);
    }

    @Test
    @DisplayName("list：分页查询认证档案并关联人员信息")
    void listShouldJoinStaffInfo() {
        StaffProfile profile = profile(5L, true, false);
        when(profileRepository.search(eq(true), eq(null), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(profile), PageRequest.of(0, 10), 1));
        when(staffRepository.findByUserIdIn(List.of(5L))).thenReturn(List.of(staff(1L, 5L)));

        var page = staffProfileService.list(true, null, "  ", 1, 10);

        assertThat(page.records()).singleElement()
                .satisfies(r -> assertThat(r.name()).isEqualTo("张师傅"));
        assertThat(page.total()).isEqualTo(1);
    }

    @Test
    @DisplayName("list：空结果不查询人员")
    void listShouldHandleEmptyPage() {
        when(profileRepository.search(eq(null), eq(null), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        var page = staffProfileService.list(null, null, null, 1, 10);

        assertThat(page.records()).isEmpty();
    }

    @Test
    @DisplayName("get：档案不存在返回 40400")
    void getShouldFailWhenProfileMissing() {
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(profileRepository.findByUserId(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> staffProfileService.get(5L))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(40400);
    }

    @Test
    @DisplayName("get：人员不存在返回 70001")
    void getShouldFailWhenStaffMissing() {
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> staffProfileService.get(5L))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(70001);
    }

    @Test
    @DisplayName("update：已有档案更新认证状态并写审计")
    void updateShouldModifyExistingProfile() {
        AuthUser operator = new AuthUser(1L, "admin01", UserRole.ADMIN, "jti", Instant.now());
        StaffProfile existing = profile(5L, false, false);
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(profileRepository.findByUserId(5L)).thenReturn(Optional.of(existing));

        StaffProfileResponse response = staffProfileService.update(5L,
                new StaffProfileUpdateRequest(true, true), operator);

        assertThat(response.identityVerified()).isTrue();
        assertThat(response.qualificationVerified()).isTrue();
        verify(profileRepository).save(existing);
        verify(auditLogService).record(operator, "STAFF", "AUDIT", "STAFF_PROFILE", 5L,
                "身份认证=true，资质认证=true");
    }

    @Test
    @DisplayName("update：无档案时新建并保存")
    void updateShouldCreateWhenProfileMissing() {
        AuthUser operator = new AuthUser(1L, "admin01", UserRole.ADMIN, "jti", Instant.now());
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(profileRepository.findByUserId(5L)).thenReturn(Optional.empty());
        when(profileRepository.save(any(StaffProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        StaffProfileResponse response = staffProfileService.update(5L,
                new StaffProfileUpdateRequest(true, false), operator);

        assertThat(response.identityVerified()).isTrue();
        assertThat(response.qualificationVerified()).isFalse();
    }

    private Staff staff(Long id, Long userId) {
        Staff staff = new Staff();
        staff.setId(id);
        staff.setUserId(userId);
        staff.setName("张师傅");
        staff.setPhone("13800000000");
        staff.setServiceType("保洁清洗");
        return staff;
    }

    private StaffProfile profile(Long userId, boolean identity, boolean qualification) {
        StaffProfile profile = new StaffProfile();
        profile.setUserId(userId);
        profile.setIdentityVerified(identity);
        profile.setQualificationVerified(qualification);
        return profile;
    }
}
