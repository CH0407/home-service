package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.StaffApplicationRequest;
import com.homeservice.entity.StaffApplication;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.ApplicationStatus;
import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.StaffApplicationRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.security.IdCardCrypto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffApplicationServiceTest {

    @Mock
    private StaffApplicationRepository applicationRepository;
    @Mock
    private SysUserRepository userRepository;
    @Mock
    private StaffRepository staffRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private PrivateDocumentService privateDocumentService;
    @Mock
    private StaffQualificationService staffQualificationService;
    @Mock
    private IdCardCrypto idCardCrypto;

    @InjectMocks
    private StaffApplicationService service;

    @BeforeEach
    void setUpCrypto() {
        lenient().when(idCardCrypto.encrypt(anyString())).thenReturn("enc:v1:opaque-ciphertext");
        lenient().when(idCardCrypto.decrypt(anyString())).thenReturn("110101199001011234");
    }

    @Test
    @DisplayName("submit：已有待审核或通过申请返回 90003")
    void submitShouldRejectDuplicate() {
        when(applicationRepository.existsByUserIdAndStatusIn(eq(5L), any())).thenReturn(true);
        assertThatThrownBy(() -> service.submit(5L, request()))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(90003);
    }

    @Test
    @DisplayName("submit：成功创建待审核申请并脱敏身份证")
    void submitShouldCreatePendingApplication() {
        when(applicationRepository.existsByUserIdAndStatusIn(eq(5L), any())).thenReturn(false);
        when(applicationRepository.save(any(StaffApplication.class))).thenAnswer(inv -> {
            StaffApplication app = inv.getArgument(0);
            app.setId(10L);
            return app;
        });

        var response = service.submit(5L, request());

        assertThat(response.status()).isEqualTo(ApplicationStatus.PENDING);
        assertThat(response.name()).isEqualTo("李师傅");
        assertThat(response.idCardMasked()).startsWith("1101").endsWith("1234").contains("*");
        ArgumentCaptor<StaffApplication> captor = ArgumentCaptor.forClass(StaffApplication.class);
        verify(applicationRepository).save(captor.capture());
        assertThat(captor.getValue().getIdCard()).startsWith("enc:v1:").doesNotContain("110101199001011234");
    }

    @Test
    @DisplayName("mine：返回最近一次申请与历史")
    void mineShouldReturnHistory() {
        StaffApplication app = application(1L, ApplicationStatus.PENDING);
        when(applicationRepository.findByUserIdOrderBySubmittedAtDescIdDesc(5L)).thenReturn(List.of(app));

        var response = service.mine(5L);

        assertThat(response.latest()).isNotNull();
        assertThat(response.history()).hasSize(1);
    }

    @Test
    @DisplayName("mine：无申请时 latest 为空")
    void mineShouldHandleEmpty() {
        when(applicationRepository.findByUserIdOrderBySubmittedAtDescIdDesc(5L)).thenReturn(List.of());
        var response = service.mine(5L);
        assertThat(response.latest()).isNull();
        assertThat(response.history()).isEmpty();
    }

    @Test
    @DisplayName("listAdmin：分页查询")
    void listAdminShouldReturnPage() {
        when(applicationRepository.search(eq(ApplicationStatus.PENDING), eq(null), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(application(1L, ApplicationStatus.PENDING)),
                        PageRequest.of(0, 10), 1));

        var page = service.listAdmin(ApplicationStatus.PENDING, " ", " ", 1, 10);

        assertThat(page.records()).hasSize(1);
    }

    @Test
    @DisplayName("detail：不存在返回 90001")
    void detailShouldFailWhenMissing() {
        when(applicationRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.detail(1L))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(90001);
    }

    @Test
    @DisplayName("detail：返回申请详情")
    void detailShouldReturnApplication() {
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(application(1L, ApplicationStatus.PENDING)));
        var response = service.detail(1L);
        assertThat(response.id()).isEqualTo(1L);
    }

    @Test
    @DisplayName("approve：通过后创建人员档案并将 USER 升级为 STAFF")
    void approveShouldCreateStaffAndUpgradeUser() {
        StaffApplication app = application(1L, ApplicationStatus.PENDING);
        SysUser user = new SysUser();
        user.setId(5L);
        user.setRole(UserRole.USER);
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.empty());
        when(staffQualificationService.countMatchedCategories("保洁清洗")).thenReturn(1);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        var response = service.approve(admin(), 1L, "资料齐全");

        assertThat(response.status()).isEqualTo(ApplicationStatus.APPROVED);
        verify(staffRepository).save(any());
        verify(userRepository).save(user);
        assertThat(user.getRole()).isEqualTo(UserRole.STAFF);
        verify(notificationService).send(eq(5L), eq("入驻申请审核通过"), any(), eq(NotificationType.AUDIT),
                eq(NotificationRelatedType.APPLICATION), eq(1L));
    }

    @Test
    @DisplayName("approve：非待审核状态返回 90002")
    void approveShouldRejectNonPending() {
        StaffApplication app = application(1L, ApplicationStatus.APPROVED);
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        assertThatThrownBy(() -> service.approve(admin(), 1L, null))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(90002);
    }

    @Test
    @DisplayName("approve：已有人档且因资质到期被停单时，按资质续期通过并解除停单")
    void approveShouldRenewExistingStaff() {
        StaffApplication app = application(1L, ApplicationStatus.PENDING);
        com.homeservice.entity.Staff existing = new com.homeservice.entity.Staff();
        existing.setId(8L);
        existing.setUserId(5L);
        existing.setStatus(com.homeservice.entity.enums.StaffStatus.IDLE);
        existing.setBlockedFlag(Boolean.TRUE);
        existing.setBlockedReason("服务资质已到期，需重新提交审核");
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(existing));
        when(staffRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(staffQualificationService.countMatchedCategories("保洁清洗")).thenReturn(1);

        var response = service.approve(admin(), 1L, "资质续期");

        assertThat(response.status()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(existing.getBlockedFlag()).isFalse();
        assertThat(existing.getBlockedReason()).isNull();
        verify(staffRepository).save(existing);
        verify(notificationService).send(eq(5L), eq("资质更新审核通过"), any(), eq(NotificationType.AUDIT),
                eq(NotificationRelatedType.APPLICATION), eq(1L));
    }

    @Test
    @DisplayName("approve：服务类型无法匹配任何服务分类时返回 90002")
    void approveShouldRejectUnmatchedCategory() {
        StaffApplication app = application(1L, ApplicationStatus.PENDING);
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        when(staffQualificationService.countMatchedCategories("保洁清洗")).thenReturn(0);
        assertThatThrownBy(() -> service.approve(admin(), 1L, null))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(90002);
        verify(staffRepository, never()).save(any());
    }

    @Test
    @DisplayName("reject：驳回理由为空返回 10001")
    void rejectShouldRequireNote() {
        assertThatThrownBy(() -> service.reject(admin(), 1L, "   "))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(10001);
    }

    @Test
    @DisplayName("reject：成功驳回并通知申请人")
    void rejectShouldMarkRejected() {
        StaffApplication app = application(1L, ApplicationStatus.PENDING);
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));

        var response = service.reject(admin(), 1L, " 证件不清晰 ");

        assertThat(response.status()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(response.reviewNote()).isEqualTo("证件不清晰");
        verify(notificationService).send(eq(5L), eq("入驻申请未通过"), any(), eq(NotificationType.AUDIT),
                eq(NotificationRelatedType.APPLICATION), eq(1L));
        verify(auditLogService).record(any(), eq("STAFF"), eq("AUDIT"), eq("STAFF_APPLICATION"), eq(1L),
                eq("审核驳回：证件不清晰"));
    }

    @Test
    @DisplayName("reject：非待审核状态返回 90002")
    void rejectShouldRejectNonPending() {
        StaffApplication app = application(1L, ApplicationStatus.REJECTED);
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        assertThatThrownBy(() -> service.reject(admin(), 1L, "理由"))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(90002);
    }

    @Test
    @DisplayName("batchApprove：缺失计入失败，待审核计入成功，重复 id 去重")
    void batchApproveShouldCountSuccessAndFailure() {
        StaffApplication pending = application(2L, ApplicationStatus.PENDING);
        when(applicationRepository.findById(1L)).thenReturn(Optional.empty());
        when(applicationRepository.findById(2L)).thenReturn(Optional.of(pending));
        when(applicationRepository.findById(3L)).thenReturn(Optional.empty());
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.empty());
        when(staffQualificationService.countMatchedCategories("保洁清洗")).thenReturn(1);
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        var result = service.batchApprove(admin(), List.of(1L, 2L, 3L, 2L), null);

        assertThat(result.success()).isEqualTo(1);
        assertThat(result.failed()).isEqualTo(2);
    }

    @Test
    @DisplayName("batchReject：理由为空 10001；正常逐条处理")
    void batchRejectShouldProcessEach() {
        assertThatThrownBy(() -> service.batchReject(admin(), List.of(1L), null))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(10001);

        StaffApplication pending = application(1L, ApplicationStatus.PENDING);
        StaffApplication done = application(2L, ApplicationStatus.REJECTED);
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(pending));
        when(applicationRepository.findById(2L)).thenReturn(Optional.of(done));
        when(applicationRepository.findById(3L)).thenReturn(Optional.empty());

        var result = service.batchReject(admin(), List.of(1L, 2L, 3L), "资料不全");

        assertThat(result.success()).isEqualTo(1);
        assertThat(result.failed()).isEqualTo(2);
        verify(applicationRepository, never()).deleteById(any());
    }

    private AuthUser admin() {
        return new AuthUser(1L, "admin01", UserRole.ADMIN, "jti", Instant.now());
    }

    private StaffApplicationRequest request() {
        return new StaffApplicationRequest(" 李师傅 ", Gender.MALE, "13800000000", "110101199001011234",
                " 保洁清洗 ", 5, "自我介绍", "健康证", "[1]",
                LocalDate.now().plusYears(1));
    }

    private StaffApplication application(Long id, ApplicationStatus status) {
        StaffApplication app = new StaffApplication();
        app.setId(id);
        app.setUserId(5L);
        app.setName("李师傅");
        app.setGender(Gender.MALE);
        app.setPhone("13800000000");
        app.setIdCard("110101199001011234");
        app.setServiceType("保洁清洗");
        app.setYearsOfExperience(5);
        app.setIntro("自我介绍");
        app.setQualifications("健康证");
        app.setCredentialFiles("[\"/uploads/a.jpg\"]");
        app.setCredentialExpireAt(LocalDate.now().plusYears(1));
        app.setStatus(status);
        return app;
    }
}
