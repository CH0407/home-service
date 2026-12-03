package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.response.AuditLogResponse;
import com.homeservice.entity.AuditLog;
import com.homeservice.entity.enums.AuditResult;
import com.homeservice.repository.AuditLogRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 审计日志：只读查询 + 供其他 service 追加记录。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public PageResult<AuditLogResponse> list(String module, String targetType, Long targetId, String keyword,
                                             Integer page, Integer pageSize) {
        return PageResult.from(
                auditLogRepository.search(blankToNull(module), blankToNull(targetType), targetId,
                        blankToNull(keyword), PageSupport.of(page, pageSize,
                                Sort.by(Sort.Direction.DESC, "createdAt"))),
                AuditLogResponse::from);
    }

    public AuditLogResponse detail(Long id) {
        return auditLogRepository.findById(id)
                .map(AuditLogResponse::from)
                .orElseThrow(() -> new BizException(120001, "审计日志不存在", HttpStatus.NOT_FOUND));
    }

    /** 追加一条审计记录；调用方需保证已在事务内。 */
    @Transactional
    public void record(AuthUser operator, String module, String action, String targetType, Long targetId, String note) {
        AuditLog log = new AuditLog();
        log.setOperatorId(operator == null ? null : operator.id());
        log.setOperatorUsername(operator == null ? "system" : operator.username());
        log.setModule(module);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setResult(AuditResult.SUCCESS);
        log.setNote(note);
        auditLogRepository.save(log);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
