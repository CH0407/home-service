-- =====================================================================
-- V9__item_rank_weights.sql · 服务项目综合排序权重（纯增量）
-- 依据：服务项目列表综合排序公式
--   rank = item_rank_staff_weight × 服务人员分数 / 100
--        + item_rank_freshness_weight × 新鲜度
--   新鲜度 = 1 / (1 + 发布天数 / 7)
-- 说明：不修改已有迁移；INSERT IGNORE 保证重复执行不报错、不覆盖运营调整值。
-- =====================================================================
INSERT IGNORE INTO ranking_config (config_key, config_value) VALUES
    ('item_rank_staff_weight', '0.6'),
    ('item_rank_freshness_weight', '0.4');
