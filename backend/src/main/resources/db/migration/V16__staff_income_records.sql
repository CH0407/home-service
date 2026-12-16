-- =====================================================================
-- V16__staff_income_records.sql · 服务人员收入与结算（纯增量）
-- 说明：
--   1. 订单完成后按 settlement.commission_rate 拆出平台抽成与服务人员净收入；
--   2. settle_date 遵循 T+1：完成日 + 1 天；
--   3. 每个订单最多一条收入记录（唯一索引兜底），重复执行结算任务不会重复计费；
--   4. 本轮只生成结算明细，不做提现/微信商家转账（渠道待接入）。
-- =====================================================================

CREATE TABLE staff_income_records (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    staff_id         BIGINT        NOT NULL COMMENT '服务人员 ID',
    order_id         BIGINT        NOT NULL COMMENT '来源订单 ID',
    order_no         VARCHAR(40)   NOT NULL COMMENT '订单号快照',
    gross_amount_fen BIGINT        NOT NULL COMMENT '订单金额（分）',
    commission_rate  DECIMAL(5, 4) NOT NULL COMMENT '平台抽成比例快照',
    commission_fen   BIGINT        NOT NULL COMMENT '平台抽成（分）',
    net_amount_fen   BIGINT        NOT NULL COMMENT '服务人员净收入（分）',
    settle_date      DATE          NOT NULL COMMENT '结算日期（完成日 + 1 天）',
    status           VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待出款 / SETTLED 已出款',
    settled_at       DATETIME(6)   DEFAULT NULL COMMENT '出款完成时间',
    created_at       DATETIME(6)   NOT NULL COMMENT '创建时间',
    updated_at       DATETIME(6)   NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_income_order (order_id),
    KEY idx_staff_income_staff_date (staff_id, settle_date),
    KEY idx_staff_income_status (status),
    CONSTRAINT fk_staff_income_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT fk_staff_income_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT ck_staff_income_amount
        CHECK (gross_amount_fen >= 0 AND commission_fen >= 0 AND net_amount_fen >= 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员收入与结算明细';
