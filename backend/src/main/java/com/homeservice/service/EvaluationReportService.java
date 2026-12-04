package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.ReportCreateRequest;
import com.homeservice.dto.request.ReportHandleRequest;
import com.homeservice.dto.response.EvaluationReportResponse;
import com.homeservice.entity.Evaluation;
import com.homeservice.entity.EvaluationReport;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.ReportStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.EvaluationReportRepository;
import com.homeservice.repository.EvaluationRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 评价举报：被评价服务人员对恶意/虚假评价发起举报，管理员标记成立或不成立。
 *
 * <p>依据：docs/10 第 6.2 节「互评与刷评」与第 7 节「申诉机制」；举报成立后对应评价不再计入评分统计。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EvaluationReportService {

    private final EvaluationReportRepository reportRepository;
    private final EvaluationRepository evaluationRepository;
    private final StaffRepository staffRepository;
    private final StaffScoreService staffScoreService;
    private final AuditLogService auditLogService;

    /** 服务人员举报与本人相关的评价。 */
    @Transactional(rollbackFor = Exception.class)
    public EvaluationReportResponse submit(AuthUser operator, Long evaluationId, ReportCreateRequest request) {
        if (operator.role() == UserRole.ADMIN || operator.role() == UserRole.SUPER_ADMIN) {
            throw new BizException(1003, "管理员不参与评价举报", HttpStatus.FORBIDDEN);
        }
        Staff staff = staffRepository.findByUserId(operator.id())
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new BizException(140004, "评价不存在", HttpStatus.NOT_FOUND));
        if (evaluation.getStaffId() == null || !evaluation.getStaffId().equals(staff.getId())) {
            throw new BizException(140006, "只能举报与本人相关的评价", HttpStatus.FORBIDDEN);
        }
        if (reportRepository.existsByEvaluationIdAndReporterUserId(evaluationId, operator.id())) {
            throw new BizException(140003, "该评价已举报", HttpStatus.CONFLICT);
        }

        EvaluationReport report = new EvaluationReport();
        report.setEvaluationId(evaluationId);
        report.setOrderId(evaluation.getOrderId());
        report.setStaffId(evaluation.getStaffId());
        report.setReporterUserId(operator.id());
        report.setReason(request.reason().trim());
        report.setStatus(ReportStatus.PENDING);
        try {
            reportRepository.saveAndFlush(report);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(140003, "该评价已举报", HttpStatus.CONFLICT);
        }

        auditLogService.record(operator, "EVALUATION", "REPORT", "EVALUATION_REPORT", report.getId(),
                "举报评价 " + evaluationId + "，理由：" + report.getReason());
        return EvaluationReportResponse.of(report, staff, evaluation);
    }

    /** 管理端分页查询举报。 */
    public PageResult<EvaluationReportResponse> list(ReportStatus status, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<EvaluationReport> reports = status == null
                ? reportRepository.findAllByOrderByCreatedAtDesc(pageable)
                : reportRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        Map<Long, Staff> staffMap = loadStaff(reports.getContent());
        Map<Long, Evaluation> evaluationMap = loadEvaluations(reports.getContent());
        return PageResult.from(reports, report -> EvaluationReportResponse.of(report,
                staffMap.get(report.getStaffId()), evaluationMap.get(report.getEvaluationId())));
    }

    /** 管理员标记举报成立或不成立；成立时触发对应服务人员重算。 */
    @Transactional(rollbackFor = Exception.class)
    public EvaluationReportResponse handle(AuthUser operator, Long reportId, ReportHandleRequest request) {
        ReportStatus target = request.status();
        if (target != ReportStatus.VALID && target != ReportStatus.INVALID) {
            throw new BizException(140005, "处理结果只能是 VALID 或 INVALID");
        }
        EvaluationReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BizException(140007, "举报不存在", HttpStatus.NOT_FOUND));
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new BizException(140005, "举报已处理", HttpStatus.CONFLICT);
        }

        report.setStatus(target);
        report.setHandledBy(operator.id());
        report.setHandledAt(LocalDateTime.now());
        report.setHandleNote(blankToNull(request.note()));
        reportRepository.save(report);

        auditLogService.record(operator, "EVALUATION", "REPORT_HANDLE", "EVALUATION_REPORT", report.getId(),
                "举报结果：" + target + (report.getHandleNote() == null ? "" : "，备注：" + report.getHandleNote()));

        if (target == ReportStatus.VALID) {
            recalculateStaff(report.getStaffId(), "举报成立重算");
        }

        Staff staff = report.getStaffId() == null ? null : staffRepository.findById(report.getStaffId()).orElse(null);
        Evaluation evaluation = evaluationRepository.findById(report.getEvaluationId()).orElse(null);
        return EvaluationReportResponse.of(report, staff, evaluation);
    }

    private void recalculateStaff(Long staffId, String reason) {
        if (staffId == null) {
            return;
        }
        staffRepository.findById(staffId)
                .ifPresent(staff -> staffScoreService.recalculate(staff.getUserId(), reason));
    }

    private Map<Long, Staff> loadStaff(Collection<EvaluationReport> reports) {
        List<Long> staffIds = reports.stream()
                .map(EvaluationReport::getStaffId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        if (staffIds.isEmpty()) {
            return Map.of();
        }
        return staffRepository.findAllById(staffIds).stream()
                .collect(Collectors.toMap(Staff::getId, staff -> staff));
    }

    private Map<Long, Evaluation> loadEvaluations(Collection<EvaluationReport> reports) {
        List<Long> evaluationIds = reports.stream()
                .map(EvaluationReport::getEvaluationId)
                .distinct()
                .toList();
        if (evaluationIds.isEmpty()) {
            return Map.of();
        }
        return evaluationRepository.findAllById(evaluationIds).stream()
                .collect(Collectors.toMap(Evaluation::getId, evaluation -> evaluation));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
