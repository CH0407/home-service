-- =====================================================================
-- V10__ranking_weights_five.sql · 五维度权重（纯增量）
-- 五个维度：服务评分、成交活跃、资质认证、取消控制、举报控制。
-- 权重合计必须为 1，管理端保存时校验。
-- 说明：
--   1. 将旧的 weight_quality / weight_reliability 键重命名为 weight_rating / weight_volume，
--      保留原有行，不做删除；
--   2. 新增 weight_cancellation / weight_report；
--   3. 默认值按五维模型对齐：0.40 / 0.25 / 0.10 / 0.15 / 0.10。
-- =====================================================================
UPDATE ranking_config SET config_key = 'weight_rating' WHERE config_key = 'weight_quality';
UPDATE ranking_config SET config_key = 'weight_volume' WHERE config_key = 'weight_reliability';

INSERT IGNORE INTO ranking_config (config_key, config_value) VALUES
    ('weight_rating', '0.40'),
    ('weight_volume', '0.25'),
    ('weight_qualification', '0.10'),
    ('weight_cancellation', '0.15'),
    ('weight_report', '0.10');

UPDATE ranking_config SET config_value = '0.40' WHERE config_key = 'weight_rating';
UPDATE ranking_config SET config_value = '0.25' WHERE config_key = 'weight_volume';
UPDATE ranking_config SET config_value = '0.10' WHERE config_key = 'weight_qualification';
UPDATE ranking_config SET config_value = '0.15' WHERE config_key = 'weight_cancellation';
UPDATE ranking_config SET config_value = '0.10' WHERE config_key = 'weight_report';
