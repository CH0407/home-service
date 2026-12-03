package com.homeservice.dto.response;

import com.homeservice.entity.AuditLog;
import com.homeservice.entity.enums.AuditResult;

import java.time.LocalDateTime;

/** 审计日志响应。 */
public record AuditLogResponse(
        Long id,
        Long operatorId,
        String operatorUsername,
        String module,
        String action,
        String targetType,
        Long targetId,
        AuditResult result,
        String ip,
        String detail,
        String note,
        LocalDateTime createdAt
) {

    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getOperatorId(), log.getOperatorUsername(), log.getModule(),
                log.getAction(), log.getTargetType(), log.getTargetId(), log.getResult(), log.getIp(),
                log.getDetail(), log.getNote(), log.getCreatedAt());
    }
}
