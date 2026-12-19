ALTER TABLE service_order
    ADD COLUMN offer_expires_at DATETIME(6) DEFAULT NULL COMMENT '服务人员接单邀请截止时间' AFTER accepted_at,
    ADD KEY idx_order_offer_expires (status, offer_expires_at);

UPDATE service_order
SET offer_expires_at = DATE_ADD(created_at, INTERVAL 30 MINUTE)
WHERE status = 'PENDING_CONFIRM' AND staff_id IS NOT NULL AND offer_expires_at IS NULL;

INSERT INTO platform_configs (config_key, config_value, value_type, description, created_at, updated_at)
VALUES ('order.worker_offer_timeout_minutes', '30', 'INT',
        '服务人员接单邀请有效分钟数；超时邀请失效并回到平台处理', NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE description = VALUES(description), updated_at = NOW(6);
