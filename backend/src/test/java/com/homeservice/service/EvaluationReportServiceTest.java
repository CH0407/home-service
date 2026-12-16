package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.ReportCreateRequest;
import com.homeservice.dto.request.ReportHandleRequest;
import com.homeservice.entity.Evaluation;
import com.homeservice.entity.EvaluationReport;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.ReportStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.EvaluationReportRepository;
import com.homeservice.repository.EvaluationRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvaluationReportServiceTest {

    @Mock
    private EvaluationReportRepository reportRepository;
    @Mock
    private EvaluationRepository evaluationRepository;
    @Mock
    private StaffRepository staffRepository;
    @Mock
    private StaffScoreService staffScoreService;
    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private EvaluationReportService service;

    @Test
    @DisplayName("submit：管理员不可举报评价")
    void submitShouldRejectAdmin() {
        AuthUser admin = new AuthUser(1L, "admin01", UserRole.ADMIN, "jti", Instant.now());
        assertThatThrownBy(() -> service.submit(admin, 1L, new ReportCreateRequest("恶意评价")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(1003);
    }

    @Test
    @DisplayName("submit：非服务人员返回 70001")
    void submitShouldFailWhenStaffMissing() {
        AuthUser user = new AuthUser(5L, "2024001", UserRole.USER, "jti", Instant.now());
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.submit(user, 1L, new ReportCreateRequest("恶意评价")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(70001);
    }

    @Test
    @DisplayName("submit：评价不存在返回 140004")
    void submitShouldFailWhenEvaluationMissing() {
        AuthUser user = staffUser();
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(evaluationRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.submit(user, 1L, new ReportCreateRequest("恶意评价")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(140004);
    }

    @Test
    @DisplayName("submit：不能举报他人评价")
    void submitShouldRejectOthersEvaluation() {
        AuthUser user = staffUser();
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(evaluationRepository.findById(1L)).thenReturn(Optional.of(evaluation(1L, 2L)));
        assertThatThrownBy(() -> service.submit(user, 1L, new ReportCreateRequest("恶意评价")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(140006);
    }

    @Test
    @DisplayName("submit：重复举报返回 140003（含并发唯一键冲突）")
    void submitShouldRejectDuplicate() {
        AuthUser user = staffUser();
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(evaluationRepository.findById(1L)).thenReturn(Optional.of(evaluation(1L, 1L)));
        when(reportRepository.existsByEvaluationIdAndReporterUserId(1L, 5L)).thenReturn(true);
        assertThatThrownBy(() -> service.submit(user, 1L, new ReportCreateRequest("恶意评价")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(140003);

        when(reportRepository.existsByEvaluationIdAndReporterUserId(1L, 5L)).thenReturn(false);
        when(reportRepository.saveAndFlush(any(EvaluationReport.class)))
                .thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> service.submit(user, 1L, new ReportCreateRequest("恶意评价")))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(140003);
    }

    @Test
    @DisplayName("submit：成功创建待处理举报并写审计")
    void submitShouldCreateReport() {
        AuthUser user = staffUser();
        when(staffRepository.findByUserId(5L)).thenReturn(Optional.of(staff(1L, 5L)));
        when(evaluationRepository.findById(1L)).thenReturn(Optional.of(evaluation(1L, 1L)));
        when(reportRepository.existsByEvaluationIdAndReporterUserId(1L, 5L)).thenReturn(false);

        var response = service.submit(user, 1L, new ReportCreateRequest(" 恶意评价 "));

        assertThat(response.status()).isEqualTo(ReportStatus.PENDING);
        assertThat(response.reason()).isEqualTo("恶意评价");
        verify(reportRepository).saveAndFlush(any(EvaluationReport.class));
        verify(auditLogService).record(eq(user), eq("EVALUATION"), eq("REPORT"),
                eq("EVALUATION_REPORT"), any(), eq("举报评价 1，理由：恶意评价"));
    }

    @Test
    @DisplayName("list：按状态分页查询并拼接评价、人员信息")
    void listShouldJoinRelations() {
        EvaluationReport report = report(1L, 1L, 1L, ReportStatus.PENDING);
        report.setId(7L);
        when(reportRepository.findByStatusOrderByCreatedAtDesc(eq(ReportStatus.PENDING), any()))
                .thenReturn(new PageImpl<>(List.of(report), PageRequest.of(0, 10), 1));
        when(staffRepository.findAllById(List.of(1L))).thenReturn(List.of(staff(1L, 5L)));
        when(evaluationRepository.findAllById(List.of(1L))).thenReturn(List.of(evaluation(1L, 1L)));

        var page = service.list(ReportStatus.PENDING, 1, 10);

        assertThat(page.records()).singleElement()
                .satisfies(r -> assertThat(r.evaluationRating()).isEqualTo(5));
    }

    @Test
    @DisplayName("list：空结果与 null 状态使用全量查询")
    void listShouldHandleEmpty() {
        when(reportRepository.findAllByOrderByCreatedAtDesc(any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));
        var page = service.list(null, 1, 10);
        assertThat(page.records()).isEmpty();
    }

    @Test
    @DisplayName("handle：目标状态非法返回 140005")
    void handleShouldValidateTargetStatus() {
        AuthUser admin = admin();
        assertThatThrownBy(() -> service.handle(admin, 1L,
                new ReportHandleRequest(ReportStatus.PENDING, null)))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(140005);
    }

    @Test
    @DisplayName("handle：举报不存在返回 140007")
    void handleShouldFailWhenReportMissing() {
        AuthUser admin = admin();
        when(reportRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.handle(admin, 1L,
                new ReportHandleRequest(ReportStatus.VALID, null)))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(140007);
    }

    @Test
    @DisplayName("handle：已处理举报不可重复处理")
    void handleShouldRejectProcessedReport() {
        AuthUser admin = admin();
        EvaluationReport report = report(1L, 1L, 1L, ReportStatus.INVALID);
        when(reportRepository.findById(1L)).thenReturn(Optional.of(report));
        assertThatThrownBy(() -> service.handle(admin, 1L,
                new ReportHandleRequest(ReportStatus.VALID, null)))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).getCode())
                .isEqualTo(140005);
    }

    @Test
    @DisplayName("handle：成立时触发服务人员重算并写审计")
    void handleValidShouldRecalculate() {
        AuthUser admin = admin();
        EvaluationReport report = report(1L, 1L, 1L, ReportStatus.PENDING);
        report.setId(7L);
        when(reportRepository.findById(7L)).thenReturn(Optional.of(report));
        Staff staff = staff(1L, 5L);
        when(staffRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(evaluationRepository.findById(1L)).thenReturn(Optional.of(evaluation(1L, 1L)));
        when(staffScoreService.recalculate(any(), any())).thenReturn(null);

        var response = service.handle(admin, 7L, new ReportHandleRequest(ReportStatus.VALID, " 属实 "));

        assertThat(response.status()).isEqualTo(ReportStatus.VALID);
        verify(staffScoreService).recalculate(5L, "举报成立重算");
        verify(reportRepository).save(report);
    }

    @Test
    @DisplayName("handle：不成立时不触发重算")
    void handleInvalidShouldNotRecalculate() {
        AuthUser admin = admin();
        EvaluationReport report = report(1L, 1L, 1L, ReportStatus.PENDING);
        report.setId(7L);
        when(reportRepository.findById(7L)).thenReturn(Optional.of(report));
        when(staffRepository.findById(1L)).thenReturn(Optional.empty());
        when(evaluationRepository.findById(1L)).thenReturn(Optional.empty());

        var response = service.handle(admin, 7L, new ReportHandleRequest(ReportStatus.INVALID, ""));

        assertThat(response.status()).isEqualTo(ReportStatus.INVALID);
        verify(staffScoreService, never()).recalculate(any(), any());
    }

    private AuthUser staffUser() {
        return new AuthUser(5L, "staff", UserRole.STAFF, "jti", Instant.now());
    }

    private AuthUser admin() {
        return new AuthUser(1L, "admin01", UserRole.ADMIN, "jti", Instant.now());
    }

    private Staff staff(Long id, Long userId) {
        Staff staff = new Staff();
        staff.setId(id);
        staff.setUserId(userId);
        staff.setName("张师傅");
        return staff;
    }

    private Evaluation evaluation(Long id, Long staffId) {
        Evaluation evaluation = new Evaluation();
        evaluation.setId(id);
        evaluation.setStaffId(staffId);
        evaluation.setOrderId(100L);
        evaluation.setRating(5);
        evaluation.setContent("很好");
        return evaluation;
    }

    private EvaluationReport report(Long evaluationId, Long orderId, Long staffId, ReportStatus status) {
        EvaluationReport report = new EvaluationReport();
        report.setEvaluationId(evaluationId);
        report.setOrderId(orderId);
        report.setStaffId(staffId);
        report.setReporterUserId(5L);
        report.setReason("恶意评价");
        report.setStatus(status);
        return report;
    }
}
