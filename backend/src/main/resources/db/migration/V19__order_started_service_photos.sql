-- =====================================================================
-- V19__order_started_service_photos.sql · 订单「服务中」节点（纯增量）
-- 说明：
--   1. 新增 IN_SERVICE（服务中）状态与 START 轨迹动作：已确认 → 服务中 → 已完成；
--   2. 开始服务必须上传 1–3 张现场照片（服务层校验，落库为 JSON 数组）、记录 started_at；
--   3. V1 的 CHECK 约束为枚举白名单，新增枚举值须先删除旧约束再重建；
--   4. 生成列 confirmed_*_slot_key 只对 CONFIRMED 生效，进入服务中后自动释放时段唯一键，
--      服务中的订单已进入履约阶段，不再参与新预约的时段冲突判断。
-- =====================================================================

ALTER TABLE service_order
    ADD COLUMN started_at DATETIME DEFAULT NULL COMMENT '开始服务时间' AFTER accepted_at,
    ADD COLUMN service_photos VARCHAR(1000) DEFAULT NULL
        COMMENT '开始服务现场照片 URL 列表（JSON 数组，1-3 张）' AFTER started_at;

ALTER TABLE service_order DROP CHECK ck_service_order_status;
ALTER TABLE service_order
    ADD CONSTRAINT ck_service_order_status CHECK (status IN ('PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE',
                                                             'COMPLETED', 'CANCELLED', 'REJECTED'));

ALTER TABLE order_operation_log DROP CHECK ck_order_operation_log_action;
ALTER TABLE order_operation_log
    ADD CONSTRAINT ck_order_operation_log_action CHECK (action IN ('CREATE', 'CONFIRM', 'START', 'REJECT', 'PAY',
                                                                   'CHECK_IN', 'CHECK_OUT', 'RESCHEDULE',
                                                                   'REASSIGN', 'CANCEL', 'COMPLETE'));

ALTER TABLE order_operation_log DROP CHECK ck_order_operation_log_from_status;
ALTER TABLE order_operation_log
    ADD CONSTRAINT ck_order_operation_log_from_status CHECK (from_status IS NULL OR from_status IN
        ('PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE', 'COMPLETED', 'CANCELLED', 'REJECTED'));

ALTER TABLE order_operation_log DROP CHECK ck_order_operation_log_to_status;
ALTER TABLE order_operation_log
    ADD CONSTRAINT ck_order_operation_log_to_status CHECK (to_status IS NULL OR to_status IN
        ('PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE', 'COMPLETED', 'CANCELLED', 'REJECTED'));
