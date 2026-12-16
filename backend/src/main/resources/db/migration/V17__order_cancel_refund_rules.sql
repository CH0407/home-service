-- =====================================================================
-- V17__order_cancel_refund_rules.sql · 取消费阶梯规则与预约时限（纯增量）
-- 说明：
--   1. 不修改 V1–V16；
--   2. 取消费改为「24 小时免费窗 + 10% 违约金、单笔上限 50 元」阶梯规则，
--      旧参数 order.cancel_fee_fen 停用（保留行避免历史配置丢失，值归零并标记停用）；
--   3. 新增下单最晚提前量、自助改约截止两项预约时限参数；
--   4. 参数由 PlatformConfigService 读取，管理端「平台参数」页可调整并写审计日志。
-- =====================================================================

INSERT INTO platform_configs (config_key, config_value, value_type, description, created_at, updated_at)
VALUES ('order.cancel_free_hours', '24', 'INT',
        '取消免费窗：距服务开始不少于该小时数取消不收取消费', NOW(6), NOW(6)),
       ('order.cancel_fee_rate', '0.10', 'DECIMAL',
        '取消费比例：免费窗内取消按实付金额的该比例收取违约金', NOW(6), NOW(6)),
       ('order.cancel_fee_cap_fen', '5000', 'INT',
        '单笔取消费上限（分），5000 即 50 元', NOW(6), NOW(6)),
       ('booking.min_lead_minutes', '120', 'INT',
        '下单最晚提前量（分钟）：距服务开始不足该时长不可下单', NOW(6), NOW(6)),
       ('booking.reschedule_min_minutes', '240', 'INT',
        '自助改约截止（分钟）：距服务开始不足该时长不可自助改约', NOW(6), NOW(6));

UPDATE platform_configs
SET config_value = '0',
    description  = '已停用：取消费改由 order.cancel_free_hours / order.cancel_fee_rate / order.cancel_fee_cap_fen 计算'
WHERE config_key = 'order.cancel_fee_fen';
