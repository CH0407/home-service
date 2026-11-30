package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.Notification;
import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 站内通知业务层
 */
@Service
@Transactional
public class NotificationService {

    /** 通知类型：申请提醒 */
    public static final String TYPE_APPLY = "申请提醒";

    /** 通知类型：审核结果 */
    public static final String TYPE_REVIEW = "审核结果";

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /** 发送通知给指定用户 */
    public Notification send(User user, String title, String content, String type) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setReadFlag(false);
        notification.setCreatedAt(LocalDateTime.now());
        return notificationRepository.save(notification);
    }

    /** 用户全部通知（最多 50 条） */
    @Transactional(readOnly = true)
    public List<Notification> listFor(Long userId) {
        return notificationRepository.findTop50ByUserIdOrderByIdDesc(userId);
    }

    /** 用户最近 5 条通知 */
    @Transactional(readOnly = true)
    public List<Notification> listRecent(Long userId) {
        return notificationRepository.findTop5ByUserIdOrderByIdDesc(userId);
    }

    /** 未读通知数量 */
    @Transactional(readOnly = true)
    public long countUnread(Long userId) {
        return userId == null ? 0 : notificationRepository.countByUserIdAndReadFlagFalse(userId);
    }

    /** 全部标记为已读 */
    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId);
    }
}
