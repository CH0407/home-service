-- =====================================================================
-- V13__order_refunded_fen_bigint.sql · 已退款金额改为 BIGINT（纯增量）
-- 说明：
--   1. 不修改 V1–V12，不清空、不重建任何已有表；
--   2. refunded_fen 与 order_payment.amount_fen、order_refund.amount_fen 口径统一为 BIGINT，
--      避免多次大额退款时 INT 溢出为负数并触发 ck_service_order_refunded 校验失败；
--   3. 原有 ck_service_order_refunded（refunded_fen >= 0）约束继续有效。
-- =====================================================================

ALTER TABLE service_order
    MODIFY COLUMN refunded_fen BIGINT NOT NULL DEFAULT 0 COMMENT '已退款摘要（分）';
