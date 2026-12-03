-- =====================================================================
-- V6 · 支付成功唯一兜底（docs/03-数据库.md 3.8）
-- 同一订单最多一笔 SUCCESS：仅在 SUCCESS 时输出 order_id，其余为 NULL。
-- =====================================================================
ALTER TABLE order_payment
    ADD COLUMN success_order_key BIGINT
        GENERATED ALWAYS AS (CASE WHEN status = 'SUCCESS' THEN order_id ELSE NULL END) VIRTUAL
        COMMENT '成功支付的订单键，用于同一订单最多一笔成功支付',
    ADD UNIQUE KEY uk_order_payment_success_order (success_order_key);
