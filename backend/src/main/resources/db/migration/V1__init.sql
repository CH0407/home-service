-- =====================================================================
-- V1__init.sql · 家政上门服务平台 · MySQL 8 初始化建表
-- 依据：docs/03-数据库.md（12 张表、英文状态码 + CHECK、金额分、生成列唯一约束）
-- 约定：InnoDB / utf8mb4 / utf8mb4_0900_ai_ci；主键 BIGINT AUTO_INCREMENT；
--       金额一律整数分（_fen）；每表含 created_at、updated_at。
-- 注意：本脚本由 Flyway 管理，禁止手工修改已执行过的版本；结构变更请新增 V2__*.sql。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. sys_user · 账号
-- ---------------------------------------------------------------------
CREATE TABLE sys_user (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    phone           VARCHAR(20)  NOT NULL COMMENT '手机号，登录凭证',
    username        VARCHAR(50)  DEFAULT NULL COMMENT '兼容旧账号的登录名',
    password        VARCHAR(100) NOT NULL COMMENT '仅存 BCrypt 哈希（60 字符）',
    nickname        VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
    avatar_url      VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT 'USER/STAFF/ADMIN/SUPER_ADMIN',
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/RESTRICTED/BLOCKED',
    session_version BIGINT       NOT NULL DEFAULT 0 COMMENT '强制下线版本号',
    last_login_at   DATETIME     DEFAULT NULL COMMENT '最近登录时间',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_phone (phone),
    UNIQUE KEY uk_sys_user_username (username),
    KEY idx_sys_user_role_status (role, status),
    CONSTRAINT ck_sys_user_role CHECK (role IN ('USER', 'STAFF', 'ADMIN', 'SUPER_ADMIN')),
    CONSTRAINT ck_sys_user_status CHECK (status IN ('ACTIVE', 'RESTRICTED', 'BLOCKED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='账号';

-- ---------------------------------------------------------------------
-- 2. user_address · 地址簿
-- ---------------------------------------------------------------------
CREATE TABLE user_address (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT       NOT NULL COMMENT '归属用户',
    contact_name  VARCHAR(50)  NOT NULL COMMENT '联系人',
    contact_phone VARCHAR(20)  NOT NULL COMMENT '联系电话',
    region        VARCHAR(100) NOT NULL COMMENT '省市区文本',
    detail        VARCHAR(200) NOT NULL COMMENT '详细地址',
    is_default    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否默认地址',
    remark        VARCHAR(200) DEFAULT NULL COMMENT '备注',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_user_address_user_default (user_id, is_default),
    CONSTRAINT fk_user_address_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='用户地址簿';

-- ---------------------------------------------------------------------
-- 3. service_category · 服务分类
-- ---------------------------------------------------------------------
CREATE TABLE service_category (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name       VARCHAR(50)  NOT NULL COMMENT '分类名称',
    sort_order INT          NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
    enabled    TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否启用',
    icon_url   VARCHAR(255) DEFAULT NULL COMMENT '分类图标',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_category_name (name),
    KEY idx_service_category_enabled_sort (enabled, sort_order)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务分类';

-- ---------------------------------------------------------------------
-- 4. service_item · 服务项目（交易对象，系统无「商品」实体）
-- ---------------------------------------------------------------------
CREATE TABLE service_item (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    category_id      BIGINT       NOT NULL COMMENT '所属分类',
    name             VARCHAR(100) NOT NULL COMMENT '项目名称',
    summary          VARCHAR(255) DEFAULT NULL COMMENT '一句话卖点',
    price_fen        INT          NOT NULL COMMENT '单价（分）',
    unit             VARCHAR(20)  NOT NULL COMMENT '计价单位：次/小时/平方米',
    duration_minutes INT          DEFAULT NULL COMMENT '标准服务时长（分钟）',
    description      TEXT         DEFAULT NULL COMMENT '项目说明',
    cover_url        VARCHAR(255) DEFAULT NULL COMMENT '封面图地址',
    status           VARCHAR(20)  NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE/OFF_SHELF',
    sales_count      INT          NOT NULL DEFAULT 0 COMMENT '已成交量缓存',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_service_item_status_category (status, category_id),
    CONSTRAINT fk_service_item_category FOREIGN KEY (category_id) REFERENCES service_category (id),
    CONSTRAINT ck_service_item_price CHECK (price_fen >= 0),
    CONSTRAINT ck_service_item_status CHECK (status IN ('ON_SALE', 'OFF_SHELF'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务项目';

-- ---------------------------------------------------------------------
-- 5. staff · 服务人员档案
-- ---------------------------------------------------------------------
CREATE TABLE staff (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id             BIGINT       NOT NULL COMMENT '关联账号',
    name                VARCHAR(50)  NOT NULL COMMENT '姓名',
    gender              VARCHAR(10)  NOT NULL DEFAULT 'UNKNOWN' COMMENT 'MALE/FEMALE/UNKNOWN',
    phone               VARCHAR(20)  NOT NULL COMMENT '联系电话',
    service_type        VARCHAR(100) NOT NULL COMMENT '技能/服务类型标签',
    years_of_experience INT          DEFAULT NULL COMMENT '从业年限',
    rating              DECIMAL(3, 2) DEFAULT NULL COMMENT '评分缓存 0.00-5.00',
    served_count        INT          NOT NULL DEFAULT 0 COMMENT '服务次数',
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING_REVIEW' COMMENT 'PENDING_REVIEW/REJECTED/IDLE/BOOKED/SERVED',
    blocked_flag        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '平台拉黑标记',
    blocked_reason      VARCHAR(200) DEFAULT NULL COMMENT '拉黑原因',
    hire_date           DATE         DEFAULT NULL COMMENT '入驻日期',
    intro               VARCHAR(500) DEFAULT NULL COMMENT '自我介绍',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_user (user_id),
    KEY idx_staff_status_service (status, service_type),
    KEY idx_staff_blocked (blocked_flag),
    CONSTRAINT fk_staff_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_staff_gender CHECK (gender IN ('MALE', 'FEMALE', 'UNKNOWN')),
    CONSTRAINT ck_staff_status CHECK (status IN ('PENDING_REVIEW', 'REJECTED', 'IDLE', 'BOOKED', 'SERVED')),
    CONSTRAINT ck_staff_rating CHECK (rating IS NULL OR (rating >= 0 AND rating <= 5))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员档案';

-- ---------------------------------------------------------------------
-- 6. staff_application · 入驻申请
-- ---------------------------------------------------------------------
CREATE TABLE staff_application (
    id                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id              BIGINT       NOT NULL COMMENT '申请人账号',
    name                 VARCHAR(50)  NOT NULL COMMENT '真实姓名',
    gender               VARCHAR(10)  NOT NULL DEFAULT 'UNKNOWN' COMMENT 'MALE/FEMALE/UNKNOWN',
    phone                VARCHAR(20)  NOT NULL COMMENT '联系电话',
    id_card              VARCHAR(18)  NOT NULL COMMENT '身份证号（敏感，展示脱敏）',
    service_type         VARCHAR(100) NOT NULL COMMENT '申请的服务类型',
    years_of_experience  INT          DEFAULT NULL COMMENT '从业年限',
    intro                VARCHAR(500) DEFAULT NULL COMMENT '自我介绍',
    qualifications       VARCHAR(500) NOT NULL COMMENT '资质说明',
    credential_files     TEXT         DEFAULT NULL COMMENT '证照文件 URL 列表（JSON 数组）',
    credential_expire_at DATE         DEFAULT NULL COMMENT '证照到期日',
    status               VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    reviewer_id          BIGINT       DEFAULT NULL COMMENT '审核管理员',
    reviewed_at          DATETIME     DEFAULT NULL COMMENT '审核时间',
    review_note          VARCHAR(500) DEFAULT NULL COMMENT '审核备注',
    submitted_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
    version              INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_staff_application_status_submitted (status, submitted_at),
    KEY idx_staff_application_user_status (user_id, status),
    CONSTRAINT fk_staff_application_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_staff_application_reviewer FOREIGN KEY (reviewer_id) REFERENCES sys_user (id),
    CONSTRAINT ck_staff_application_gender CHECK (gender IN ('MALE', 'FEMALE', 'UNKNOWN')),
    CONSTRAINT ck_staff_application_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='入驻申请';

-- ---------------------------------------------------------------------
-- 7. service_order · 订单主表
--    生成列 confirmed_item_slot_key / confirmed_staff_slot_key：
--    status = 'CONFIRMED' 时输出「业务 ID + 30 分钟时间片」，否则 NULL；
--    唯一索引利用「多行 NULL 不冲突」实现条件唯一。
-- ---------------------------------------------------------------------
CREATE TABLE service_order (
    id                        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no                  VARCHAR(40)  NOT NULL COMMENT '业务订单号',
    user_id                   BIGINT       NOT NULL COMMENT '下单客户',
    item_id                   BIGINT       NOT NULL COMMENT '服务项目',
    staff_id                  BIGINT       DEFAULT NULL COMMENT '上门人员',
    address_id                BIGINT       DEFAULT NULL COMMENT '命中的地址簿',
    contact_name              VARCHAR(50)  NOT NULL COMMENT '联系人姓名快照',
    contact_phone             VARCHAR(20)  NOT NULL COMMENT '联系电话快照',
    address_text              VARCHAR(255) NOT NULL COMMENT '上门地址快照',
    item_name_snapshot        VARCHAR(100) NOT NULL COMMENT '项目名称快照',
    unit_price_fen            INT          NOT NULL COMMENT '单价快照（分）',
    quantity                  INT          NOT NULL COMMENT '数量',
    total_amount_fen          BIGINT       NOT NULL COMMENT '应付总额（分）',
    status                    VARCHAR(20)  NOT NULL DEFAULT 'PENDING_CONFIRM' COMMENT 'PENDING_CONFIRM/CONFIRMED/COMPLETED/CANCELLED/REJECTED',
    service_start_at          DATETIME     NOT NULL COMMENT '预约上门开始时间',
    service_end_at            DATETIME     DEFAULT NULL COMMENT '预约上门结束时间',
    accepted_at               DATETIME     DEFAULT NULL COMMENT '接单时间',
    completed_at              DATETIME     DEFAULT NULL COMMENT '完成时间',
    cancelled_at              DATETIME     DEFAULT NULL COMMENT '取消时间',
    cancelled_by              VARCHAR(20)  DEFAULT NULL COMMENT 'USER/STAFF/ADMIN/SYSTEM',
    cancel_reason             VARCHAR(200) DEFAULT NULL COMMENT '取消/拒绝原因',
    cancel_fee_fen            INT          NOT NULL DEFAULT 0 COMMENT '取消费（分）',
    refunded_fen              INT          NOT NULL DEFAULT 0 COMMENT '已退款摘要（分）',
    remark                    VARCHAR(500) DEFAULT NULL COMMENT '客户备注',
    version                   INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    confirmed_item_slot_key   VARCHAR(64)
        GENERATED ALWAYS AS (CASE
                                 WHEN status = 'CONFIRMED'
                                     THEN CONCAT(item_id, '#',
                                                 DATE_FORMAT(service_start_at, '%Y%m%d%H'),
                                                 IF(MINUTE(service_start_at) < 30, '0', '1'))
                                 ELSE NULL END) VIRTUAL COMMENT '已确认订单的项目+时间片键',
    confirmed_staff_slot_key  VARCHAR(64)
        GENERATED ALWAYS AS (CASE
                                 WHEN status = 'CONFIRMED' AND staff_id IS NOT NULL
                                     THEN CONCAT(staff_id, '#',
                                                 DATE_FORMAT(service_start_at, '%Y%m%d%H'),
                                                 IF(MINUTE(service_start_at) < 30, '0', '1'))
                                 ELSE NULL END) VIRTUAL COMMENT '已确认订单的人员+时间片键',
    created_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
    updated_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_order_no (order_no),
    UNIQUE KEY uk_service_order_confirmed_item_slot (confirmed_item_slot_key),
    UNIQUE KEY uk_service_order_confirmed_staff_slot (confirmed_staff_slot_key),
    KEY idx_service_order_user_created (user_id, created_at),
    KEY idx_service_order_status_service_start (status, service_start_at),
    KEY idx_service_order_staff_service_start (staff_id, service_start_at),
    CONSTRAINT fk_service_order_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_service_order_item FOREIGN KEY (item_id) REFERENCES service_item (id),
    CONSTRAINT fk_service_order_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT fk_service_order_address FOREIGN KEY (address_id) REFERENCES user_address (id),
    CONSTRAINT ck_service_order_status CHECK (status IN ('PENDING_CONFIRM', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'REJECTED')),
    CONSTRAINT ck_service_order_cancelled_by CHECK (cancelled_by IS NULL OR cancelled_by IN ('USER', 'STAFF', 'ADMIN', 'SYSTEM')),
    CONSTRAINT ck_service_order_unit_price CHECK (unit_price_fen >= 0),
    CONSTRAINT ck_service_order_quantity CHECK (quantity > 0),
    CONSTRAINT ck_service_order_total_amount CHECK (total_amount_fen >= 0),
    CONSTRAINT ck_service_order_cancel_fee CHECK (cancel_fee_fen >= 0),
    CONSTRAINT ck_service_order_refunded CHECK (refunded_fen >= 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='订单主表';

-- ---------------------------------------------------------------------
-- 8. order_payment · 支付单
-- ---------------------------------------------------------------------
CREATE TABLE order_payment (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    payment_no        VARCHAR(40)  NOT NULL COMMENT '支付单号',
    order_id          BIGINT       NOT NULL COMMENT '订单',
    user_id           BIGINT       NOT NULL COMMENT '付款人',
    channel           VARCHAR(20)  NOT NULL COMMENT 'WECHAT/ALIPAY/MOCK',
    amount_fen        BIGINT       NOT NULL COMMENT '支付金额（分）',
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SUCCESS/FAILED/CLOSED',
    external_trade_no VARCHAR(64)  DEFAULT NULL COMMENT '渠道交易号',
    paid_at           DATETIME     DEFAULT NULL COMMENT '支付成功时间',
    fail_reason       VARCHAR(200) DEFAULT NULL COMMENT '失败原因',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_payment_no (payment_no),
    UNIQUE KEY uk_order_payment_channel_trade (channel, external_trade_no),
    KEY idx_order_payment_order_created (order_id, created_at),
    KEY idx_order_payment_status_created (status, created_at),
    CONSTRAINT fk_order_payment_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT fk_order_payment_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_order_payment_channel CHECK (channel IN ('WECHAT', 'ALIPAY', 'MOCK')),
    CONSTRAINT ck_order_payment_status CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED', 'CLOSED')),
    CONSTRAINT ck_order_payment_amount CHECK (amount_fen > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='支付单';

-- ---------------------------------------------------------------------
-- 9. order_refund · 退款单
-- ---------------------------------------------------------------------
CREATE TABLE order_refund (
    id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    refund_no          VARCHAR(40)  NOT NULL COMMENT '退款单号',
    payment_id         BIGINT       NOT NULL COMMENT '支付单',
    order_id           BIGINT       NOT NULL COMMENT '订单',
    amount_fen         BIGINT       NOT NULL COMMENT '退款金额（分）',
    reason             VARCHAR(200) NOT NULL COMMENT '退款原因',
    status             VARCHAR(20)  NOT NULL DEFAULT 'PROCESSING' COMMENT 'PROCESSING/SUCCESS/FAILED',
    operator_id        BIGINT       DEFAULT NULL COMMENT '发起退款的管理员',
    external_refund_no VARCHAR(64)  DEFAULT NULL COMMENT '渠道退款单号',
    fail_reason        VARCHAR(200) DEFAULT NULL COMMENT '退款失败原因',
    finished_at        DATETIME     DEFAULT NULL COMMENT '完成时间',
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_refund_no (refund_no),
    KEY idx_order_refund_payment (payment_id),
    KEY idx_order_refund_order_created (order_id, created_at),
    KEY idx_order_refund_status_created (status, created_at),
    CONSTRAINT fk_order_refund_payment FOREIGN KEY (payment_id) REFERENCES order_payment (id),
    CONSTRAINT fk_order_refund_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT fk_order_refund_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id),
    CONSTRAINT ck_order_refund_status CHECK (status IN ('PROCESSING', 'SUCCESS', 'FAILED')),
    CONSTRAINT ck_order_refund_amount CHECK (amount_fen > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='退款单';

-- ---------------------------------------------------------------------
-- 10. order_operation_log · 订单轨迹（只追加）
-- ---------------------------------------------------------------------
CREATE TABLE order_operation_log (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id            BIGINT       NOT NULL COMMENT '订单',
    action              VARCHAR(30)  NOT NULL COMMENT 'CREATE/CONFIRM/REJECT/PAY/CHECK_IN/CHECK_OUT/RESCHEDULE/REASSIGN/CANCEL/COMPLETE',
    from_status         VARCHAR(20)  DEFAULT NULL COMMENT '变更前订单状态',
    to_status           VARCHAR(20)  DEFAULT NULL COMMENT '变更后订单状态',
    operator_type       VARCHAR(20)  NOT NULL COMMENT 'USER/STAFF/ADMIN/SYSTEM',
    operator_id         BIGINT       DEFAULT NULL COMMENT '操作账号，系统动作为空',
    old_service_start_at DATETIME    DEFAULT NULL COMMENT '改约前上门时间',
    new_service_start_at DATETIME    DEFAULT NULL COMMENT '改约后上门时间',
    old_staff_id        BIGINT       DEFAULT NULL COMMENT '改派前人员（历史快照，不建外键）',
    new_staff_id        BIGINT       DEFAULT NULL COMMENT '改派后人员（历史快照，不建外键）',
    reason              VARCHAR(200) DEFAULT NULL COMMENT '改约/改派/取消原因',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '动作发生时间',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '与 created_at 相同，本表只追加',
    PRIMARY KEY (id),
    KEY idx_order_operation_log_order_created (order_id, created_at),
    KEY idx_order_operation_log_operator_created (operator_id, created_at),
    KEY idx_order_operation_log_action_created (action, created_at),
    CONSTRAINT fk_order_operation_log_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT fk_order_operation_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id),
    CONSTRAINT ck_order_operation_log_action CHECK (action IN ('CREATE', 'CONFIRM', 'REJECT', 'PAY', 'CHECK_IN', 'CHECK_OUT', 'RESCHEDULE', 'REASSIGN', 'CANCEL', 'COMPLETE')),
    CONSTRAINT ck_order_operation_log_operator_type CHECK (operator_type IN ('USER', 'STAFF', 'ADMIN', 'SYSTEM')),
    CONSTRAINT ck_order_operation_log_from_status CHECK (from_status IS NULL OR from_status IN ('PENDING_CONFIRM', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'REJECTED')),
    CONSTRAINT ck_order_operation_log_to_status CHECK (to_status IS NULL OR to_status IN ('PENDING_CONFIRM', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'REJECTED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='订单操作轨迹';

-- ---------------------------------------------------------------------
-- 11. notification · 站内通知
-- ---------------------------------------------------------------------
CREATE TABLE notification (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT       NOT NULL COMMENT '接收人',
    title         VARCHAR(100) NOT NULL COMMENT '标题',
    content       VARCHAR(500) NOT NULL COMMENT '内容',
    type          VARCHAR(30)  NOT NULL COMMENT 'APPLICATION/AUDIT/ORDER/RESCHEDULE/SYSTEM',
    channel       VARCHAR(20)  NOT NULL DEFAULT 'IN_APP' COMMENT 'IN_APP/SMS/PUSH',
    template_code VARCHAR(50)  DEFAULT NULL COMMENT '模板编码（逻辑引用）',
    read_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '已读标记',
    sent_status   VARCHAR(20)  NOT NULL DEFAULT 'SENT' COMMENT 'PENDING/SENT/FAILED',
    sent_at       DATETIME     DEFAULT NULL COMMENT '发送时间',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_notification_user_read_created (user_id, read_flag, created_at),
    KEY idx_notification_sent_status (sent_status, created_at),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_notification_type CHECK (type IN ('APPLICATION', 'AUDIT', 'ORDER', 'RESCHEDULE', 'SYSTEM')),
    CONSTRAINT ck_notification_channel CHECK (channel IN ('IN_APP', 'SMS', 'PUSH')),
    CONSTRAINT ck_notification_sent_status CHECK (sent_status IN ('PENDING', 'SENT', 'FAILED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='站内通知';

-- ---------------------------------------------------------------------
-- 12. audit_log · 审计日志（只追加）
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    operator_id       BIGINT       DEFAULT NULL COMMENT '操作账号，系统动作为空',
    operator_username VARCHAR(50)  NOT NULL COMMENT '操作人用户名快照',
    module            VARCHAR(30)  NOT NULL COMMENT 'AUTH/ORDER/ITEM/STAFF/REFUND/PERMISSION/CONFIG',
    action            VARCHAR(30)  NOT NULL COMMENT 'CREATE/UPDATE/AUDIT/REASSIGN/REFUND/RESET/LOGIN',
    target_type       VARCHAR(30)  DEFAULT NULL COMMENT '对象类型（逻辑引用）',
    target_id         BIGINT       DEFAULT NULL COMMENT '对象 ID（逻辑引用）',
    result            VARCHAR(20)  NOT NULL COMMENT 'SUCCESS/FAILURE',
    ip                VARCHAR(45)  DEFAULT NULL COMMENT '操作来源 IP',
    detail            JSON         DEFAULT NULL COMMENT '变更前后值等结构化明细（不含敏感凭据）',
    note              VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '与 created_at 相同，本表只追加',
    PRIMARY KEY (id),
    KEY idx_audit_log_created (created_at),
    KEY idx_audit_log_operator_created (operator_id, created_at),
    KEY idx_audit_log_target (target_type, target_id),
    KEY idx_audit_log_module_created (module, created_at),
    CONSTRAINT fk_audit_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id),
    CONSTRAINT ck_audit_log_result CHECK (result IN ('SUCCESS', 'FAILURE'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='审计日志';
