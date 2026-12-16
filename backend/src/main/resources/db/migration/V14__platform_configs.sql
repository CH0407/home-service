-- =====================================================================
-- V14__platform_configs.sql · 平台参数中心（纯增量）
-- 说明：
--   1. 不修改 V1–V13；
--   2. 抽成比例、结算周期、可约时段粒度、订单超时等平台级参数统一落库，
--      由 PlatformConfigService 读取，避免散落在 Java 常量里；
--   3. 新增权限点 platform:config（修改平台参数），仅授予明确授权的账号。
-- =====================================================================

CREATE TABLE platform_configs (
    config_key   VARCHAR(64)  NOT NULL COMMENT '配置键，格式 领域.名称',
    config_value VARCHAR(255) NOT NULL COMMENT '配置值，按 value_type 解析',
    value_type   VARCHAR(16)  NOT NULL DEFAULT 'STRING' COMMENT 'STRING / INT / DECIMAL / BOOLEAN',
    description  VARCHAR(255) NOT NULL COMMENT '配置说明',
    updated_by   BIGINT       DEFAULT NULL COMMENT '最后修改账号 ID',
    created_at   DATETIME(6)  NOT NULL COMMENT '创建时间',
    updated_at   DATETIME(6)  NOT NULL COMMENT '更新时间',
    PRIMARY KEY (config_key),
    CONSTRAINT ck_platform_configs_value_type
        CHECK (value_type IN ('STRING', 'INT', 'DECIMAL', 'BOOLEAN'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='平台参数中心';

INSERT INTO platform_configs (config_key, config_value, value_type, description, created_at, updated_at)
VALUES ('booking.mode', 'PICK_SLOT', 'STRING',
        '接单模式：PICK_SLOT 按时段选人（当前）；ASSIGN 管理员指派；GRAB 服务人员抢单', NOW(6), NOW(6)),
       ('booking.slot_minutes', '30', 'INT',
        '可约时段粒度（分钟），同时用于订单时段唯一索引口径', NOW(6), NOW(6)),
       ('booking.advance_days', '14', 'INT',
        '客户可提前预约的最大天数', NOW(6), NOW(6)),
       ('order.confirm_timeout_hours', '48', 'INT',
        '待确认订单超过该小时数仍未接单，系统自动取消', NOW(6), NOW(6)),
       ('order.cancel_fee_fen', '0', 'INT',
        '已确认且未开始服务的订单取消时扣除的费用（分）', NOW(6), NOW(6)),
       ('order.max_active_per_user', '10', 'INT',
        '单个客户允许同时在途的订单上限', NOW(6), NOW(6)),
       ('settlement.commission_rate', '0.0500', 'DECIMAL',
        '平台抽成比例，0.05 表示 5%', NOW(6), NOW(6)),
       ('settlement.cycle', 'T+1', 'STRING',
        '结算周期：服务完成次日生成结算单', NOW(6), NOW(6)),
       ('settlement.time', '02:00', 'STRING',
        '每日结算任务执行时刻（HH:mm）', NOW(6), NOW(6)),
       ('settlement.channel', 'WECHAT_TRANSFER', 'STRING',
        '结算出款渠道：微信商家转账（待接入）', NOW(6), NOW(6));

INSERT IGNORE INTO sys_permission (code, name, module, type, description)
VALUES ('platform:config', '修改平台参数', 'platform', '操作',
        '调整抽成比例、结算周期、可约时段粒度、订单超时等平台参数并写审计日志');
