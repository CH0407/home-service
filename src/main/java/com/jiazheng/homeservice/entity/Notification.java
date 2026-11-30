package com.jiazheng.homeservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 站内通知实体：审核结果等消息推送给用户
 */
@Getter
@Setter
@Entity
@Table(name = "notification")
public class Notification {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 接收人 */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** 通知标题 */
    @Column(nullable = false, length = 100)
    private String title;

    /** 通知内容 */
    @Column(nullable = false, length = 500)
    private String content;

    /** 通知类型：申请提醒 / 审核结果 */
    @Column(nullable = false, length = 20)
    private String type;

    /** 是否已读 */
    @Column(nullable = false)
    private boolean readFlag = false;

    /** 发送时间 */
    @Column(nullable = false)
    private LocalDateTime createdAt;
}
