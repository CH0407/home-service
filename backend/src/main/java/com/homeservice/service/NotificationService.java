package com.homeservice.service;

import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.response.NotificationResponse;
import com.homeservice.entity.Notification;
import com.homeservice.entity.enums.NotificationChannel;
import com.homeservice.entity.enums.NotificationSendStatus;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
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

    /** 发送站内通知（当前仅站内即时落库）。 */
    @Transactional
    public void send(Long userId, String title, String content, NotificationType type) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setChannel(NotificationChannel.IN_APP);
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
