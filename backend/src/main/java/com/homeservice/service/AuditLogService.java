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

    /** 追加一条数据导出审计记录：记录操作人、时间、数据类型、数据量、格式与筛选条件。 */
    @Transactional
    public void recordExport(AuthUser operator, String datasetCode, String datasetName, long dataCount,
                             String format, String filterSummary, String result, String note) {
        AuditLog log = new AuditLog();
        log.setOperatorId(operator == null ? null : operator.id());
        log.setOperatorUsername(operator == null ? "system" : operator.username());
        log.setModule("DATA");
        log.setAction("EXPORT");
        log.setTargetType("DATA_EXPORT");
        log.setResult("FAILURE".equals(result) ? AuditResult.FAILURE : AuditResult.SUCCESS);

        String summary = "数据类型=" + datasetName + "(" + datasetCode + "); 导出数据量=" + dataCount
                + "; 格式=" + format
                + (filterSummary == null || filterSummary.isBlank() ? "" : "; 筛选=" + filterSummary)
                + (note == null || note.isBlank() ? "" : "; 说明=" + note);
        log.setNote(summary.length() > 500 ? summary.substring(0, 500) : summary);
        log.setDetail("{\"datasetCode\":\"" + jsonEscape(datasetCode)
                + "\",\"datasetName\":\"" + jsonEscape(datasetName)
                + "\",\"dataCount\":" + dataCount
                + ",\"format\":\"" + jsonEscape(format)
                + "\",\"filters\":\"" + jsonEscape(filterSummary == null ? "" : filterSummary)
                + "\",\"result\":\"" + jsonEscape(result == null ? "SUCCESS" : result) + "\"}");
        auditLogRepository.save(log);
    }

    private String jsonEscape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c >= 0x20) {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
