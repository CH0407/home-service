package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 站内通知数据访问层
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** 查询用户通知（按时间倒序，最多 50 条） */
    List<Notification> findTop50ByUserIdOrderByIdDesc(Long userId);

    /** 查询用户最近几条通知 */
    List<Notification> findTop5ByUserIdOrderByIdDesc(Long userId);

    /** 未读通知数量 */
    long countByUserIdAndReadFlagFalse(Long userId);

    /** 将用户全部未读通知标记为已读 */
    @Modifying
    @Query("update Notification n set n.readFlag = true where n.user.id = :userId and n.readFlag = false")
    int markAllRead(@Param("userId") Long userId);
}
