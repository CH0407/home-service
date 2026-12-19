package com.homeservice.dto.response;

import com.homeservice.entity.Notification;
import com.homeservice.entity.enums.NotificationChannel;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationSendStatus;
import com.homeservice.entity.enums.NotificationType;

import java.time.LocalDateTime;

/** 站内通知响应。 */
public record NotificationResponse(
        Long id,
        String title,
        String content,
        NotificationType type,
        NotificationChannel channel,
        NotificationRelatedType relatedType,
        Long relatedId,
        Boolean readFlag,
        NotificationSendStatus sentStatus,
        LocalDateTime createdAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getTitle(), notification.getContent(),
                notification.getType(), notification.getChannel(), notification.getRelatedType(),
                notification.getRelatedId(), notification.getReadFlag(),
                notification.getSentStatus(), notification.getCreatedAt());
    }
}
