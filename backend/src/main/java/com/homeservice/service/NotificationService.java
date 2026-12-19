package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.response.NotificationResponse;
import com.homeservice.entity.Notification;
import com.homeservice.entity.enums.NotificationChannel;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationSendStatus;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 站内通知。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public PageResult<NotificationResponse> list(Long userId, Integer page, Integer pageSize) {
        return PageResult.from(
                notificationRepository.findByUserIdOrderByCreatedAtDesc(userId,
                        PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"))),
                NotificationResponse::from);
    }

    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFlagFalse(userId);
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId);
    }

    /** 单条通知标记已读：仅通知接收人可操作。 */
    @Transactional
    public void markRead(Long userId, Long id) {
        Notification notification = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(40400, "通知不存在", HttpStatus.NOT_FOUND));
        if (!Boolean.TRUE.equals(notification.getReadFlag())) {
            notification.setReadFlag(true);
            notificationRepository.save(notification);
        }
    }

    /** 发送站内通知（当前仅站内即时落库），并记录关联业务对象用于点击跳转。 */
    @Transactional
    public void send(Long userId, String title, String content, NotificationType type,
                     NotificationRelatedType relatedType, Long relatedId) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setRelatedType(relatedType);
        notification.setRelatedId(relatedId);
        notification.setSentStatus(NotificationSendStatus.SENT);
        notification.setSentAt(LocalDateTime.now());
        notification.setReadFlag(false);
        notificationRepository.save(notification);
    }

    public List<NotificationResponse> recent(Long userId) {
        return notificationRepository.findTop3ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(NotificationResponse::from)
                .toList();
    }
}
