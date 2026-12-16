-- =====================================================================
-- V20__address_book_and_appointment_convert.sql · 预约转订单（纯增量）
-- 说明：
--   1. 预约单新增 order_id 记录转换后生成的订单，唯一索引保证一预约最多对应一笔订单；
--   2. 状态枚举新增 CONVERTED（已转订单），需重建 V2 的 CHECK 约束；
--   3. 客户地址簿沿用 V1 的 user_address 表，本次只补充接口与页面，不改表结构。
-- =====================================================================

ALTER TABLE appointment
    ADD COLUMN order_id BIGINT DEFAULT NULL COMMENT '转单后生成的订单 ID' AFTER user_id;

ALTER TABLE appointment
    ADD UNIQUE KEY uk_appointment_order (order_id);

ALTER TABLE appointment
    ADD CONSTRAINT fk_appointment_order FOREIGN KEY (order_id) REFERENCES service_order (id);

ALTER TABLE appointment DROP CHECK ck_appointment_status;
ALTER TABLE appointment
    ADD CONSTRAINT ck_appointment_status CHECK (status IN ('PENDING_CONFIRM', 'CONFIRMED', 'COMPLETED',
                                                           'CANCELLED', 'CONVERTED'));
