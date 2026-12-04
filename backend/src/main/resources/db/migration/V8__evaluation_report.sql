-- =====================================================================
-- V8__evaluation_report.sql · 评价举报表 + 举报扣分配置（纯增量）
-- 依据：docs/03-数据库.md（评价表 evaluation）、docs/10-服务人员权重排名规则.md（防作弊）
-- 说明：
--   1. 不修改 V1/V5/V7，不清空、不重建已有数据；
--   2. 举报由被评价服务人员发起，管理员标记「成立(VALID)/不成立(INVALID)」；
--   3. 举报成立所对应的评价不计入服务人员评分统计；
--   4. 「成交」口径为 service_order.status = 'COMPLETED'，「取消」为 'CANCELLED'。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. evaluation_report · 评价举报
-- ---------------------------------------------------------------------
CREATE TABLE evaluation_report (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    evaluation_id    BIGINT       NOT NULL COMMENT '被举报的评价（evaluation.id）',
    order_id         BIGINT       NOT NULL COMMENT '评价所属订单（service_order.id）',
    staff_id         BIGINT       DEFAULT NULL COMMENT '被评价的服务人员（staff.id）',
    reporter_user_id BIGINT       NOT NULL COMMENT '举报人账号（被评价服务人员的 sys_user.id）',
    reason           VARCHAR(500) NOT NULL COMMENT '举报理由',
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待处理/VALID成立/INVALID不成立',
    handled_by       BIGINT       DEFAULT NULL COMMENT '处理人账号（sys_user.id，逻辑引用）',
    handled_at       DATETIME     DEFAULT NULL COMMENT '处理时间',
    handle_note      VARCHAR(500) DEFAULT NULL COMMENT '处理备注',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_evaluation_report_eval_reporter (evaluation_id, reporter_user_id),
    KEY idx_evaluation_report_status_created (status, created_at),
    KEY idx_evaluation_report_staff_status (staff_id, status),
    KEY idx_evaluation_report_order (order_id),
    CONSTRAINT fk_evaluation_report_evaluation FOREIGN KEY (evaluation_id) REFERENCES evaluation (id),
    CONSTRAINT fk_evaluation_report_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT fk_evaluation_report_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT fk_evaluation_report_reporter FOREIGN KEY (reporter_user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_evaluation_report_status CHECK (status IN ('PENDING', 'VALID', 'INVALID'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='评价举报';

-- ---------------------------------------------------------------------
-- 2. ranking_config 补充举报扣分参数
--    单次举报成立扣分，与 docs/10 第 3.4 节「严重服务投诉 -5」一致。
--    INSERT IGNORE 保证重复执行不报错，也不覆盖运营已调整的值。
-- ---------------------------------------------------------------------
INSERT IGNORE INTO ranking_config (config_key, config_value) VALUES
    ('report_penalty', '5');
