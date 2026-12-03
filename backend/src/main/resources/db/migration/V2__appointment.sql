-- =====================================================================
-- V2__appointment.sql · 家政上门服务平台 · 预约单
-- 依据：docs/07-旧版页面与接口梳理.md 预约模块；独立于订单的平行资源。
-- 约定同 V1：InnoDB / utf8mb4 / utf8mb4_0900_ai_ci；主键 BIGINT AUTO_INCREMENT；
--           每表含 created_at、updated_at。
-- =====================================================================

CREATE TABLE appointment (
    id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id            BIGINT       NOT NULL COMMENT '预约人',
    item_id            BIGINT       NOT NULL COMMENT '服务项目',
    item_name_snapshot VARCHAR(100) NOT NULL COMMENT '项目名称快照',
    service_date       DATE         NOT NULL COMMENT '上门日期',
    time_slot          VARCHAR(40)  NOT NULL COMMENT '上门时段',
    status             VARCHAR(20)  NOT NULL DEFAULT 'PENDING_CONFIRM' COMMENT 'PENDING_CONFIRM/CONFIRMED/COMPLETED/CANCELLED',
    customer_name      VARCHAR(50)  NOT NULL COMMENT '联系人',
    customer_phone     VARCHAR(20)  NOT NULL COMMENT '联系电话',
    address            VARCHAR(255) NOT NULL COMMENT '上门地址',
    note               VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_appointment_user_created (user_id, created_at),
    KEY idx_appointment_status_date (status, service_date),
    CONSTRAINT fk_appointment_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_appointment_item FOREIGN KEY (item_id) REFERENCES service_item (id),
    CONSTRAINT ck_appointment_status CHECK (status IN ('PENDING_CONFIRM', 'CONFIRMED', 'COMPLETED', 'CANCELLED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='预约单';
