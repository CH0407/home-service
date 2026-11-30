package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.AuditLog;
import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 审核操作日志业务层
 */
@Service
@Transactional
public class AuditLogService {

    /** 每页记录数 */
    public static final int PAGE_SIZE = 10;

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /** 记录一次审核操作 */
    public AuditLog record(User operator, String action, String targetType,
                           Long targetId, String targetName, String note) {
        AuditLog log = new AuditLog();
        log.setOperatorUsername(operator.getUsername());
        log.setOperatorName(StringUtils.hasText(operator.getNickname())
                ? operator.getNickname() : operator.getUsername());
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setTargetName(targetName);
        log.setNote(StringUtils.hasText(note) ? note.trim() : null);
        log.setCreatedAt(LocalDateTime.now());
        return auditLogRepository.save(log);
    }

    /** 关键词分页查询 */
    @Transactional(readOnly = true)
    public Page<AuditLog> search(String keyword, int page) {
        String normalized = StringUtils.hasText(keyword) ? keyword.trim() : null;
        Pageable pageable = PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "id"));
        Page<AuditLog> result = auditLogRepository.search(normalized, pageable);
        if (result.getTotalPages() > 0 && page > result.getTotalPages()) {
            result = auditLogRepository.search(normalized,
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, pageable.getSort()));
        }
        return result;
    }

    /** 某条申请的审核日志 */
    @Transactional(readOnly = true)
    public List<AuditLog> findByTarget(String targetType, Long targetId) {
        return auditLogRepository.findByTargetTypeAndTargetIdOrderByIdDesc(targetType, targetId);
    }

    /** 最近 5 条审核日志 */
    @Transactional(readOnly = true)
    public List<AuditLog> findRecent() {
        return auditLogRepository.findTop5ByOrderByIdDesc();
    }
}
