-- =====================================================================
-- V23 · 服务后冻结期与投诉 24 小时响应
-- 说明：
--   1. 新增 settlement.hold_days（默认 7 天），结算任务只处理冻结期已满且支付成功的订单；
--   2. complaints 增加负责人、首次响应截止/时间、提醒和升级标记；
--   3. 本次只增加字段，不修改历史投诉数据。
-- =====================================================================

INSERT INTO platform_configs (config_key, config_value, value_type, description, created_at, updated_at)
VALUES ('settlement.hold_days', '7', 'INT',
        '服务完成后的售后与收入冻结天数；冻结期满后再进入可结算', NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE
    description = VALUES(description),
    updated_at = NOW(6);

ALTER TABLE complaints
    ADD COLUMN assignee_id BIGINT DEFAULT NULL COMMENT '当前客服负责人账号 ID' AFTER handler_id,
    ADD COLUMN response_due_at DATETIME(6) DEFAULT NULL COMMENT '首次响应截止时间（创建后 24 小时）' AFTER assignee_id,
    ADD COLUMN first_responded_at DATETIME(6) DEFAULT NULL COMMENT '首次实际响应时间' AFTER response_due_at,
    ADD COLUMN reminder_sent_at DATETIME(6) DEFAULT NULL COMMENT '12 小时提醒发送时间' AFTER first_responded_at,
    ADD COLUMN escalated_at DATETIME(6) DEFAULT NULL COMMENT '24 小时超时升级时间' AFTER reminder_sent_at,
    ADD KEY idx_complaint_response_sla (status, response_due_at, first_responded_at),
    ADD KEY idx_complaint_assignee_status (assignee_id, status);

UPDATE complaints
SET response_due_at = DATE_ADD(created_at, INTERVAL 24 HOUR)
WHERE response_due_at IS NULL;
