INSERT INTO platform_configs (config_key, config_value, value_type, description, created_at, updated_at)
VALUES ('payment.pay_timeout_minutes', '30', 'INT',
        '服务人员接单后客户完成支付的时限；超时自动取消并释放人员', NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE description = VALUES(description), updated_at = NOW(6);
