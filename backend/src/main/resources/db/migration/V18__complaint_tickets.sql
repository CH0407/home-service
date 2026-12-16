-- =====================================================================
-- V18__complaint_tickets.sql · 投诉工单与补偿方式（纯增量）
-- 说明：
--   1. 已完成订单不允许退款（含部分退款），售后统一由客户提交投诉，客服给出解决方案；
--   2. 「解决方案」必须记录补偿方式：线上现金红包（RED_PACKET）或优惠券（COUPON），
--      补偿金额单位分；不补偿时 compensation_type = NONE、金额为 0；
--   3. 图片证据为可选项，最多 3 张，仅允许已上传的 /uploads/ 地址（由服务层校验）；
--   4. 新增权限点 complaint:view / complaint:handle，由管理员授权清单下发。
-- =====================================================================

CREATE TABLE complaints (
    id                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id                BIGINT       NOT NULL COMMENT '关联订单',
    user_id                 BIGINT       NOT NULL COMMENT '投诉人（客户账号）',
    staff_id                BIGINT       DEFAULT NULL COMMENT '被投诉服务人员快照（订单可能已改派）',
    type                    VARCHAR(30)  NOT NULL COMMENT '投诉类型 SERVICE_QUALITY/SERVICE_ATTITUDE/LATE_ARRIVAL/PRICE_DISPUTE/OTHER',
    description             VARCHAR(1000) NOT NULL COMMENT '投诉内容',
    images                  VARCHAR(1000) DEFAULT NULL COMMENT '证据图片 URL 列表（JSON 数组，最多 3 张）',
    status                  VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待处理 / PROCESSING 处理中 / RESOLVED 已解决 / CLOSED 已关闭',
    solution                VARCHAR(500) DEFAULT NULL COMMENT '客服解决方案（处理时必填）',
    compensation_type       VARCHAR(20)  NOT NULL DEFAULT 'NONE' COMMENT '补偿方式 NONE/RED_PACKET 现金红包/COUPON 优惠券',
    compensation_amount_fen BIGINT       NOT NULL DEFAULT 0 COMMENT '补偿金额（分）',
    handler_id              BIGINT       DEFAULT NULL COMMENT '处理人账号（sys_user.id）',
    handled_at              DATETIME     DEFAULT NULL COMMENT '处理时间',
    created_at              DATETIME(6)  NOT NULL COMMENT '创建时间',
    updated_at              DATETIME(6)  NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_complaint_order (order_id),
    KEY idx_complaint_user_created (user_id, created_at),
    KEY idx_complaint_staff_created (staff_id, created_at),
    KEY idx_complaint_status_created (status, created_at),
    CONSTRAINT fk_complaint_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT fk_complaint_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_complaint_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT ck_complaint_type CHECK (type IN ('SERVICE_QUALITY', 'SERVICE_ATTITUDE', 'LATE_ARRIVAL',
                                                 'PRICE_DISPUTE', 'OTHER')),
    CONSTRAINT ck_complaint_status CHECK (status IN ('PENDING', 'PROCESSING', 'RESOLVED', 'CLOSED')),
    CONSTRAINT ck_complaint_compensation_type CHECK (compensation_type IN ('NONE', 'RED_PACKET', 'COUPON')),
    CONSTRAINT ck_complaint_compensation_amount CHECK (compensation_amount_fen >= 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='投诉工单';

INSERT INTO sys_permission (code, name, module, type, description, created_at)
VALUES ('complaint:view', '查看投诉工单', 'complaint', '菜单', '分页查看投诉工单与处理结果', NOW()),
       ('complaint:handle', '处理投诉工单', 'complaint', '操作', '填写解决方案与补偿方式并标记处理结果', NOW())
ON DUPLICATE KEY UPDATE name = VALUES(name),
                        module = VALUES(module),
                        type = VALUES(type),
                        description = VALUES(description);
