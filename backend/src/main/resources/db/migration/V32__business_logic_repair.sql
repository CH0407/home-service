-- =====================================================================
-- V32 · 业务逻辑修复（纯增量）
-- 说明：
--   1. 订单时段占用改为「服务人员 + 完整服务时段」应用层校验，移除
--      「项目/人员 + 固定 30 分钟时间片」生成列唯一索引，允许同项目
--      不同服务人员同时段接单；
--   2. 新增投诉时效独立参数 complaint.window_days，与结算冻结期解耦；
--   3. 新增结算查看/打款与排名管理权限点，便于职责分离；
--   4. 新增用户优惠券表，投诉选择优惠券补偿时落库发放记录。
-- =====================================================================

ALTER TABLE service_order
    DROP INDEX uk_service_order_confirmed_item_slot,
    DROP INDEX uk_service_order_confirmed_staff_slot,
    DROP COLUMN confirmed_item_slot_key,
    DROP COLUMN confirmed_staff_slot_key;

INSERT INTO platform_configs (config_key, config_value, value_type, description, created_at, updated_at)
VALUES ('complaint.window_days', '7', 'INT',
        '订单完成后可发起投诉的售后窗口天数（独立于结算冻结期）', NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE
    description = VALUES(description), updated_at = NOW(6);

INSERT IGNORE INTO sys_permission (code, name, module, type, description)
VALUES ('settlement:view', '查看结算与收入', 'settlement', '数据', '查询服务人员收入明细与汇总'),
       ('settlement:payout', '登记结算打款', 'settlement', '操作', '登记线下打款并标记收入记录已结算'),
       ('ranking:manage', '管理排名得分与认证', 'ranking', '操作', '核验服务人员认证档案、手工调整排名得分');

-- 兼容存量账号：原依赖 order:view_all 的账号继续拥有结算查看与打款能力，原管理员继续拥有排名管理能力
INSERT IGNORE INTO sys_user_permission (user_id, permission_id, granted_by)
SELECT up.user_id, p.id, up.granted_by
FROM sys_user_permission up
JOIN sys_permission oldp ON oldp.id = up.permission_id AND oldp.code = 'order:view_all'
JOIN sys_permission p ON p.code IN ('settlement:view', 'settlement:payout');

INSERT IGNORE INTO sys_user_permission (user_id, permission_id, granted_by)
SELECT u.id, p.id, NULL
FROM sys_user u
JOIN sys_permission p ON p.code = 'ranking:manage'
WHERE u.role = 'ADMIN';

CREATE TABLE user_coupon (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id      BIGINT       NOT NULL COMMENT '持有用户',
    complaint_id BIGINT       NOT NULL COMMENT '来源投诉工单',
    order_id     BIGINT       NOT NULL COMMENT '关联订单',
    amount_fen   BIGINT       NOT NULL COMMENT '券面金额（分）',
    status       VARCHAR(20)  NOT NULL DEFAULT 'ISSUED' COMMENT 'ISSUED/USED/EXPIRED',
    issued_at    DATETIME(6)  NOT NULL COMMENT '发放时间',
    used_at      DATETIME(6)  DEFAULT NULL COMMENT '核销时间',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_coupon_complaint (complaint_id),
    KEY idx_user_coupon_user_status (user_id, status),
    CONSTRAINT fk_user_coupon_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_user_coupon_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id),
    CONSTRAINT fk_user_coupon_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT ck_user_coupon_amount CHECK (amount_fen > 0),
    CONSTRAINT ck_user_coupon_status CHECK (status IN ('ISSUED', 'USED', 'EXPIRED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='投诉补偿优惠券';
