package com.homeservice.entity;

import com.homeservice.entity.enums.NotificationChannel;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationSendStatus;
import com.homeservice.entity.enums.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 站内通知（表 notification）。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "notification")
public class Notification extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "content", nullable = false, length = 500)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private NotificationChannel channel = NotificationChannel.IN_APP;

    /** 模板编码，逻辑引用，不建外键。 */
    @Column(name = "template_code", length = 50)
    private String templateCode;

    /** 关联业务类型，逻辑引用，历史通知为空。 */
    @Enumerated(EnumType.STRING)
    @Column(name = "related_type", length = 30)
    private NotificationRelatedType relatedType;

    /** 关联业务 ID，逻辑引用，不建外键。 */
    @Column(name = "related_id")
    private Long relatedId;

    @Column(name = "read_flag", nullable = false)
    private Boolean readFlag = Boolean.FALSE;

    @Enumerated(EnumType.STRING)
    @Column(name = "sent_status", nullable = false, length = 20)
    private NotificationSendStatus sentStatus = NotificationSendStatus.SENT;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;
}
