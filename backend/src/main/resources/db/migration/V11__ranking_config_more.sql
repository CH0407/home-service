-- =====================================================================
-- V11__ranking_config_more.sql · 防刷参数可配置（纯增量）
-- 依据：docs/10-服务人员权重排名规则.md（v1.1）
-- 说明：
--   1. 不修改 V1–V10，不清空、不重建任何已有表；
--   2. 防刷参数由 StaffStatsService 读取，缺失或非法时使用默认值；
--   3. INSERT IGNORE 保证重复执行不报错，不覆盖运营已调整的值。
-- =====================================================================

INSERT IGNORE INTO ranking_config (config_key, config_value) VALUES
    ('max_orders_per_customer', '3'),
    ('new_customer_days', '7'),
    ('new_customer_weight', '0.5');
