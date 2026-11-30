-- ============================================================================
-- 家政上门服务系统 · MySQL 8 建表脚本
-- 依据：docs/03-数据库设计.md（含 service_category 补充，已同步回写文档）
-- 字符集：utf8mb4；引擎：InnoDB
--
-- ⚠️ 警告：本脚本会先 DROP 下列 19 张表再重建，会清空这些表的全部数据。
-- 执行前请务必确认当前连接与选中的数据库，切勿在正式库或 home_service 库误执行。
-- 本脚本不包含 CREATE DATABASE / USE，请先手动选择目标库。
-- ============================================================================

SET NAMES utf8mb4;

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `sys_config`;
DROP TABLE IF EXISTS `notification_template`;
DROP TABLE IF EXISTS `sys_user_permission`;
DROP TABLE IF EXISTS `sys_permission`;
DROP TABLE IF EXISTS `complaint`;
DROP TABLE IF EXISTS `evaluation`;
DROP TABLE IF EXISTS `order_operation_log`;
DROP TABLE IF EXISTS `order_refund`;
DROP TABLE IF EXISTS `order_payment`;
DROP TABLE IF EXISTS `audit_log`;
DROP TABLE IF EXISTS `notification`;
DROP TABLE IF EXISTS `staff_application`;
DROP TABLE IF EXISTS `appointment`;
DROP TABLE IF EXISTS `service_order`;
DROP TABLE IF EXISTS `user_address`;
DROP TABLE IF EXISTS `staff`;
DROP TABLE IF EXISTS `service_item`;
DROP TABLE IF EXISTS `service_category`;
DROP TABLE IF EXISTS `sys_user`;

SET FOREIGN_KEY_CHECKS = 1;

-- ----------------------------------------------------------------------------
-- 1. 用户账号
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` VARCHAR(20) NOT NULL COMMENT '登录名，唯一',
  `password` VARCHAR(60) NOT NULL COMMENT 'BCrypt 密码哈希（固定 60 字符），禁止存明文',
  `nickname` VARCHAR(50) DEFAULT NULL COMMENT '昵称',
  `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号；测试数据统一使用 1380000xxxx 号段',
  `role` VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT '角色：USER / STAFF / ADMIN / SUPER_ADMIN',
  `status` VARCHAR(20) NOT NULL DEFAULT '正常' COMMENT '账号状态：正常 / 受限 / 拉黑',
  `session_version` BIGINT NOT NULL DEFAULT 0 COMMENT '会话版本号，用于强制下线',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_username` (`username`),
  UNIQUE KEY `uk_sys_user_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户账号';

-- ----------------------------------------------------------------------------
-- 2. 服务分类（本次补充表）
-- ----------------------------------------------------------------------------
CREATE TABLE `service_category` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(50) NOT NULL COMMENT '分类名称，唯一',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用：1 启用，0 停用',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_service_category_name` (`name`),
  KEY `idx_service_category_enabled_sort` (`enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务分类';

-- ----------------------------------------------------------------------------
-- 3. 服务项目（无“商品”实体，服务项目即交易对象）
-- ----------------------------------------------------------------------------
CREATE TABLE `service_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(100) NOT NULL COMMENT '服务项目名称',
  `category_id` BIGINT NOT NULL COMMENT '所属分类，外键 → service_category.id',
  `category` VARCHAR(50) NOT NULL COMMENT '分类名称快照，保留用于展示与兼容',
  `price` DECIMAL(10,2) NOT NULL COMMENT '单价',
  `unit` VARCHAR(20) DEFAULT NULL COMMENT '计价单位（次/小时等）',
  `duration` INT DEFAULT NULL COMMENT '服务时长（分钟）',
  `description` TEXT DEFAULT NULL COMMENT '项目说明',
  `status` VARCHAR(20) NOT NULL DEFAULT '上架' COMMENT '状态：上架 / 下架',
  PRIMARY KEY (`id`),
  KEY `idx_service_item_status_category` (`status`, `category_id`),
  KEY `idx_service_item_category_id` (`category_id`),
  CONSTRAINT `fk_service_item_category` FOREIGN KEY (`category_id`) REFERENCES `service_category` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务项目';

-- ----------------------------------------------------------------------------
-- 4. 服务人员档案
-- ----------------------------------------------------------------------------
CREATE TABLE `staff` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT DEFAULT NULL COMMENT '关联账号，外键 → sys_user.id；存量档案可为空',
  `name` VARCHAR(50) NOT NULL COMMENT '姓名（测试数据使用泛化称呼）',
  `gender` VARCHAR(10) NOT NULL COMMENT '性别',
  `phone` VARCHAR(20) NOT NULL COMMENT '联系电话（测试号段）',
  `service_type` VARCHAR(50) NOT NULL COMMENT '技能/服务类型',
  `years_of_experience` INT DEFAULT NULL COMMENT '从业年限',
  `rating` DOUBLE DEFAULT NULL COMMENT '评分缓存，后续可由评价聚合',
  `hire_date` DATE DEFAULT NULL COMMENT '入职日期',
  `status` VARCHAR(20) NOT NULL DEFAULT '在职' COMMENT '状态：在职 / 休假 / 离职',
  `blocked_flag` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '平台拉黑：1 是，0 否',
  `blocked_reason` VARCHAR(200) DEFAULT NULL COMMENT '拉黑原因',
  `blocked_at` DATETIME(6) DEFAULT NULL COMMENT '拉黑时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_staff_user_id` (`user_id`),
  KEY `idx_staff_status_service` (`status`, `service_type`),
  CONSTRAINT `fk_staff_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务人员档案';

-- ----------------------------------------------------------------------------
-- 5. 用户地址簿
-- ----------------------------------------------------------------------------
CREATE TABLE `user_address` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '所属用户，外键 → sys_user.id',
  `contact_name` VARCHAR(50) NOT NULL COMMENT '联系人',
  `contact_phone` VARCHAR(20) NOT NULL COMMENT '联系电话',
  `region` VARCHAR(100) NOT NULL COMMENT '省市区文本',
  `detail` VARCHAR(200) NOT NULL COMMENT '详细地址',
  `is_default` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否默认地址：1 是，0 否；唯一默认由应用保证',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_address_user_default` (`user_id`, `is_default`),
  CONSTRAINT `fk_user_address_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户地址簿';

-- ----------------------------------------------------------------------------
-- 6. 订单主表
-- ----------------------------------------------------------------------------
CREATE TABLE `service_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_no` VARCHAR(40) NOT NULL COMMENT '订单号，唯一',
  `user_id` BIGINT DEFAULT NULL COMMENT '下单用户，外键 → sys_user.id；存量订单可为空',
  `customer_name` VARCHAR(50) NOT NULL COMMENT '联系人快照',
  `customer_phone` VARCHAR(20) NOT NULL COMMENT '联系电话快照',
  `address_id` BIGINT DEFAULT NULL COMMENT '地址簿引用，外键 → user_address.id',
  `address` VARCHAR(255) NOT NULL COMMENT '上门地址快照',
  `item_id` BIGINT NOT NULL COMMENT '服务项目，外键 → service_item.id',
  `unit_price` DECIMAL(10,2) NOT NULL COMMENT '下单时单价快照',
  `quantity` INT NOT NULL COMMENT '数量',
  `total_amount` DECIMAL(10,2) NOT NULL COMMENT '订单总金额',
  `status` VARCHAR(20) NOT NULL DEFAULT '待支付' COMMENT '状态：待支付 / 待服务 / 服务中 / 已完成 / 已取消',
  `service_time` DATETIME(6) NOT NULL COMMENT '上门服务时间',
  `order_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '下单时间',
  `staff_id` BIGINT DEFAULT NULL COMMENT '上门人员，外键 → staff.id',
  `accepted_at` DATETIME(6) DEFAULT NULL COMMENT '接单时间',
  `checkin_at` DATETIME(6) DEFAULT NULL COMMENT '签到时间',
  `checkout_at` DATETIME(6) DEFAULT NULL COMMENT '签退时间',
  `cancel_reason` VARCHAR(200) DEFAULT NULL COMMENT '取消原因',
  `cancelled_at` DATETIME(6) DEFAULT NULL COMMENT '取消时间',
  `cancelled_by` VARCHAR(20) DEFAULT NULL COMMENT '取消方：USER / ADMIN / SYSTEM',
  `cancel_fee` DECIMAL(10,2) DEFAULT 0.00 COMMENT '取消扣费金额',
  `refund_amount` DECIMAL(10,2) DEFAULT 0.00 COMMENT '退款金额摘要，以 order_refund 为准',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_service_order_order_no` (`order_no`),
  KEY `idx_service_order_user_time` (`user_id`, `order_time`),
  KEY `idx_service_order_status_time` (`status`, `service_time`),
  KEY `idx_service_order_staff_status_time` (`staff_id`, `status`, `service_time`),
  KEY `idx_service_order_address_id` (`address_id`),
  KEY `idx_service_order_item_id` (`item_id`),
  CONSTRAINT `fk_service_order_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_service_order_address` FOREIGN KEY (`address_id`) REFERENCES `user_address` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_service_order_item` FOREIGN KEY (`item_id`) REFERENCES `service_item` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_service_order_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单主表';

-- ----------------------------------------------------------------------------
-- 7. 预约单（现有功能，与订单关系待确认）
-- ----------------------------------------------------------------------------
CREATE TABLE `appointment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `customer_name` VARCHAR(50) NOT NULL COMMENT '联系人',
  `customer_phone` VARCHAR(20) NOT NULL COMMENT '联系电话',
  `address` VARCHAR(255) NOT NULL COMMENT '地址',
  `item_id` BIGINT NOT NULL COMMENT '服务项目，外键 → service_item.id',
  `service_date` DATE NOT NULL COMMENT '预约日期',
  `time_slot` VARCHAR(50) NOT NULL COMMENT '预约时段',
  `status` VARCHAR(20) NOT NULL DEFAULT '待确认' COMMENT '状态：待确认 / 已确认 / 已完成 / 已取消',
  `note` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_appointment_status_date` (`status`, `service_date`),
  KEY `idx_appointment_item_id` (`item_id`),
  CONSTRAINT `fk_appointment_item` FOREIGN KEY (`item_id`) REFERENCES `service_item` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='预约单';

-- ----------------------------------------------------------------------------
-- 8. 入驻申请
-- ----------------------------------------------------------------------------
CREATE TABLE `staff_application` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '申请人，外键 → sys_user.id',
  `name` VARCHAR(30) NOT NULL COMMENT '姓名',
  `gender` VARCHAR(10) NOT NULL COMMENT '性别',
  `phone` VARCHAR(20) NOT NULL COMMENT '联系电话',
  `id_card` VARCHAR(18) NOT NULL COMMENT '身份证号（敏感信息，展示需脱敏）',
  `service_type` VARCHAR(50) NOT NULL COMMENT '申请的服务类型',
  `years_of_experience` INT DEFAULT NULL COMMENT '从业年限',
  `intro` VARCHAR(500) DEFAULT NULL COMMENT '自我介绍',
  `qualifications` VARCHAR(500) NOT NULL COMMENT '资质说明',
  `credential_files` TEXT DEFAULT NULL COMMENT '证照文件 URL 列表（JSON 数组）',
  `credential_expire_at` DATE DEFAULT NULL COMMENT '证照到期日',
  `status` VARCHAR(20) NOT NULL DEFAULT '待审核' COMMENT '状态：待审核 / 已通过 / 已驳回',
  `reviewer` VARCHAR(20) DEFAULT NULL COMMENT '审核人用户名快照',
  `reviewed_at` DATETIME(6) DEFAULT NULL COMMENT '审核时间',
  `review_note` VARCHAR(500) DEFAULT NULL COMMENT '审核备注/理由',
  `submitted_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '提交时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，防止重复审核',
  PRIMARY KEY (`id`),
  KEY `idx_staff_application_status_submitted` (`status`, `submitted_at`),
  KEY `idx_staff_application_user_id` (`user_id`),
  CONSTRAINT `fk_staff_application_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='家政人员入驻申请';

-- ----------------------------------------------------------------------------
-- 9. 站内通知
-- ----------------------------------------------------------------------------
CREATE TABLE `notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '接收用户，外键 → sys_user.id',
  `title` VARCHAR(100) NOT NULL COMMENT '标题',
  `content` VARCHAR(500) NOT NULL COMMENT '内容',
  `type` VARCHAR(20) NOT NULL COMMENT '业务类型（申请/审核/改约等）',
  `channel` VARCHAR(20) NOT NULL DEFAULT '站内' COMMENT '渠道：站内 / 短信 / 推送',
  `template_code` VARCHAR(50) DEFAULT NULL COMMENT '逻辑引用 notification_template.code',
  `read_flag` BIT(1) NOT NULL DEFAULT b'0' COMMENT '是否已读：1 已读，0 未读',
  `sent_status` VARCHAR(20) DEFAULT NULL COMMENT '发送状态：待发送 / 已发送 / 失败',
  `sent_at` DATETIME(6) DEFAULT NULL COMMENT '发送时间',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_user_read_created` (`user_id`, `read_flag`, `created_at`),
  CONSTRAINT `fk_notification_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内通知';

-- ----------------------------------------------------------------------------
-- 10. 操作审计日志
-- ----------------------------------------------------------------------------
CREATE TABLE `audit_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `operator_id` BIGINT DEFAULT NULL COMMENT '操作人，外键 → sys_user.id；存量日志可为空',
  `operator_username` VARCHAR(20) NOT NULL COMMENT '操作人用户名快照',
  `operator_name` VARCHAR(50) DEFAULT NULL COMMENT '操作人姓名快照',
  `module` VARCHAR(30) DEFAULT NULL COMMENT '模块：审核/订单/项目/权限等',
  `action` VARCHAR(30) NOT NULL COMMENT '动作',
  `target_type` VARCHAR(30) NOT NULL COMMENT '对象类型（逻辑引用）',
  `target_id` BIGINT NOT NULL COMMENT '对象 ID（逻辑引用）',
  `target_name` VARCHAR(50) DEFAULT NULL COMMENT '对象名称',
  `result` VARCHAR(20) DEFAULT NULL COMMENT '结果：成功 / 失败',
  `ip` VARCHAR(45) DEFAULT NULL COMMENT 'IPv4/IPv6',
  `detail` TEXT DEFAULT NULL COMMENT '变更前后值与理由等 JSON 明细，禁止写入密码/密钥',
  `note` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_audit_log_created` (`created_at`),
  KEY `idx_audit_log_operator_created` (`operator_username`, `created_at`),
  KEY `idx_audit_log_target` (`target_type`, `target_id`),
  KEY `idx_audit_log_module_created` (`module`, `created_at`),
  KEY `idx_audit_log_operator_id` (`operator_id`),
  CONSTRAINT `fk_audit_log_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作审计日志';

-- ----------------------------------------------------------------------------
-- 11. 支付单
-- ----------------------------------------------------------------------------
CREATE TABLE `order_payment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `payment_no` VARCHAR(40) NOT NULL COMMENT '支付单号，唯一',
  `order_id` BIGINT NOT NULL COMMENT '订单，外键 → service_order.id',
  `user_id` BIGINT NOT NULL COMMENT '支付用户，外键 → sys_user.id',
  `channel` VARCHAR(20) NOT NULL COMMENT '支付渠道：微信 / 支付宝 / 其他',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '支付金额',
  `status` VARCHAR(20) NOT NULL DEFAULT '待支付' COMMENT '状态：待支付 / 支付成功 / 支付失败 / 已关闭',
  `external_trade_no` VARCHAR(64) DEFAULT NULL COMMENT '渠道交易号',
  `paid_at` DATETIME(6) DEFAULT NULL COMMENT '支付成功时间',
  `fail_reason` VARCHAR(200) DEFAULT NULL COMMENT '失败原因',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_payment_no` (`payment_no`),
  UNIQUE KEY `uk_order_payment_channel_trade` (`channel`, `external_trade_no`),
  KEY `idx_order_payment_order_created` (`order_id`, `created_at`),
  KEY `idx_order_payment_status_created` (`status`, `created_at`),
  KEY `idx_order_payment_user_id` (`user_id`),
  CONSTRAINT `fk_order_payment_order` FOREIGN KEY (`order_id`) REFERENCES `service_order` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_order_payment_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='支付单';

-- ----------------------------------------------------------------------------
-- 12. 退款单
-- ----------------------------------------------------------------------------
CREATE TABLE `order_refund` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `refund_no` VARCHAR(40) NOT NULL COMMENT '退款单号，唯一',
  `payment_id` BIGINT NOT NULL COMMENT '支付单，外键 → order_payment.id',
  `order_id` BIGINT NOT NULL COMMENT '订单，外键 → service_order.id',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '退款金额',
  `reason` VARCHAR(200) NOT NULL COMMENT '退款原因',
  `status` VARCHAR(20) NOT NULL DEFAULT '处理中' COMMENT '状态：处理中 / 成功 / 失败',
  `operator_id` BIGINT DEFAULT NULL COMMENT '发起退款的管理员，外键 → sys_user.id',
  `external_refund_no` VARCHAR(64) DEFAULT NULL COMMENT '渠道退款单号',
  `fail_reason` VARCHAR(200) DEFAULT NULL COMMENT '退款失败原因',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '发起时间',
  `finished_at` DATETIME(6) DEFAULT NULL COMMENT '完成时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_refund_no` (`refund_no`),
  KEY `idx_order_refund_payment_id` (`payment_id`),
  KEY `idx_order_refund_order_id` (`order_id`),
  KEY `idx_order_refund_status_created` (`status`, `created_at`),
  KEY `idx_order_refund_operator_id` (`operator_id`),
  CONSTRAINT `fk_order_refund_payment` FOREIGN KEY (`payment_id`) REFERENCES `order_payment` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_order_refund_order` FOREIGN KEY (`order_id`) REFERENCES `service_order` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_order_refund_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='退款单';

-- ----------------------------------------------------------------------------
-- 13. 订单操作轨迹（只追加）
-- ----------------------------------------------------------------------------
CREATE TABLE `order_operation_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` BIGINT NOT NULL COMMENT '订单，外键 → service_order.id',
  `action` VARCHAR(30) NOT NULL COMMENT '动作：下单/支付成功/接单/签到/签退/改约/改派/取消/状态变更',
  `from_status` VARCHAR(20) DEFAULT NULL COMMENT '变更前状态',
  `to_status` VARCHAR(20) DEFAULT NULL COMMENT '变更后状态',
  `operator_type` VARCHAR(20) NOT NULL COMMENT '操作人类型：USER / STAFF / ADMIN / SYSTEM',
  `operator_id` BIGINT DEFAULT NULL COMMENT '操作人，外键 → sys_user.id；系统动作为空',
  `old_service_time` DATETIME(6) DEFAULT NULL COMMENT '改约前上门时间',
  `new_service_time` DATETIME(6) DEFAULT NULL COMMENT '改约后上门时间',
  `old_staff_id` BIGINT DEFAULT NULL COMMENT '改派前人员，外键 → staff.id',
  `new_staff_id` BIGINT DEFAULT NULL COMMENT '改派后人员，外键 → staff.id',
  `reason` VARCHAR(200) DEFAULT NULL COMMENT '改约/改派/取消/人工变更原因',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '动作发生时间',
  PRIMARY KEY (`id`),
  KEY `idx_order_op_order_created` (`order_id`, `created_at`),
  KEY `idx_order_op_operator_created` (`operator_id`, `created_at`),
  KEY `idx_order_op_old_staff` (`old_staff_id`),
  KEY `idx_order_op_new_staff` (`new_staff_id`),
  CONSTRAINT `fk_order_op_order` FOREIGN KEY (`order_id`) REFERENCES `service_order` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_order_op_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_order_op_old_staff` FOREIGN KEY (`old_staff_id`) REFERENCES `staff` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_order_op_new_staff` FOREIGN KEY (`new_staff_id`) REFERENCES `staff` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单操作轨迹（只追加）';

-- ----------------------------------------------------------------------------
-- 14. 评价
-- ----------------------------------------------------------------------------
CREATE TABLE `evaluation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` BIGINT NOT NULL COMMENT '订单，外键 → service_order.id；一单一评',
  `user_id` BIGINT NOT NULL COMMENT '评价人，外键 → sys_user.id',
  `staff_id` BIGINT DEFAULT NULL COMMENT '被评价人，外键 → staff.id',
  `rating` TINYINT NOT NULL COMMENT '评分 1–5 星',
  `content` VARCHAR(500) DEFAULT NULL COMMENT '评价内容',
  `image_urls` TEXT DEFAULT NULL COMMENT '评价图片 URL 列表（JSON 数组），依赖对象存储',
  `is_anonymous` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否匿名：1 是，0 否',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '评价时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_evaluation_order_id` (`order_id`),
  KEY `idx_evaluation_staff_created` (`staff_id`, `created_at`),
  KEY `idx_evaluation_user_id` (`user_id`),
  CONSTRAINT `chk_evaluation_rating` CHECK (`rating` BETWEEN 1 AND 5),
  CONSTRAINT `fk_evaluation_order` FOREIGN KEY (`order_id`) REFERENCES `service_order` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_evaluation_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_evaluation_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务评价';

-- ----------------------------------------------------------------------------
-- 15. 投诉工单
-- ----------------------------------------------------------------------------
CREATE TABLE `complaint` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` BIGINT NOT NULL COMMENT '订单，外键 → service_order.id',
  `user_id` BIGINT NOT NULL COMMENT '投诉人，外键 → sys_user.id',
  `staff_id` BIGINT DEFAULT NULL COMMENT '被投诉人员快照，外键 → staff.id',
  `type` VARCHAR(30) NOT NULL COMMENT '投诉类型（取值待确认）',
  `content` VARCHAR(1000) NOT NULL COMMENT '投诉内容',
  `status` VARCHAR(20) NOT NULL DEFAULT '待处理' COMMENT '状态：待处理 / 处理中 / 已解决 / 已关闭',
  `handler_id` BIGINT DEFAULT NULL COMMENT '处理人，外键 → sys_user.id',
  `assigned_at` DATETIME(6) DEFAULT NULL COMMENT '受理/指派时间',
  `result` VARCHAR(1000) DEFAULT NULL COMMENT '处理结果',
  `handle_note` VARCHAR(500) DEFAULT NULL COMMENT '处理理由/过程说明',
  `compensation_amount` DECIMAL(10,2) DEFAULT NULL COMMENT '赔付金额',
  `compensation_status` VARCHAR(20) DEFAULT NULL COMMENT '赔付状态：未赔付 / 已赔付 / 失败',
  `compensated_at` DATETIME(6) DEFAULT NULL COMMENT '赔付完成时间',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `handled_at` DATETIME(6) DEFAULT NULL COMMENT '处理完成时间',
  PRIMARY KEY (`id`),
  KEY `idx_complaint_status_created` (`status`, `created_at`),
  KEY `idx_complaint_order_id` (`order_id`),
  KEY `idx_complaint_user_id` (`user_id`),
  KEY `idx_complaint_staff_created` (`staff_id`, `created_at`),
  KEY `idx_complaint_handler_id` (`handler_id`),
  CONSTRAINT `fk_complaint_order` FOREIGN KEY (`order_id`) REFERENCES `service_order` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_complaint_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_complaint_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_complaint_handler` FOREIGN KEY (`handler_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='投诉工单';

-- ----------------------------------------------------------------------------
-- 16. 权限字典
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_permission` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` VARCHAR(64) NOT NULL COMMENT '权限码，唯一，如 order:refund',
  `name` VARCHAR(50) NOT NULL COMMENT '权限名称',
  `module` VARCHAR(30) NOT NULL COMMENT '所属模块',
  `type` VARCHAR(20) NOT NULL COMMENT '类型：菜单 / 操作 / 数据',
  `description` VARCHAR(200) DEFAULT NULL COMMENT '说明',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_permission_code` (`code`),
  KEY `idx_sys_permission_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限字典';

-- ----------------------------------------------------------------------------
-- 17. 用户权限（多对多中间表）
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_user_permission` (
  `user_id` BIGINT NOT NULL COMMENT '用户，外键 → sys_user.id',
  `permission_id` BIGINT NOT NULL COMMENT '权限，外键 → sys_permission.id',
  `granted_by` BIGINT DEFAULT NULL COMMENT '授权人，外键 → sys_user.id',
  `granted_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '授权时间',
  PRIMARY KEY (`user_id`, `permission_id`),
  KEY `idx_sys_user_permission_permission` (`permission_id`),
  KEY `idx_sys_user_permission_granted_by` (`granted_by`),
  CONSTRAINT `fk_sys_user_permission_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_sys_user_permission_permission` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_sys_user_permission_granted_by` FOREIGN KEY (`granted_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户权限关联';

-- ----------------------------------------------------------------------------
-- 18. 通知模板
-- ----------------------------------------------------------------------------
CREATE TABLE `notification_template` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` VARCHAR(50) NOT NULL COMMENT '模板编码，唯一',
  `name` VARCHAR(50) NOT NULL COMMENT '模板名称',
  `channel` VARCHAR(20) NOT NULL COMMENT '渠道：站内 / 短信 / 推送',
  `title_template` VARCHAR(200) NOT NULL COMMENT '标题模板',
  `content_template` VARCHAR(1000) NOT NULL COMMENT '内容模板，变量占位规则待确认',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用：1 启用，0 停用',
  `updated_by` BIGINT DEFAULT NULL COMMENT '最后修改人，外键 → sys_user.id',
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notification_template_code` (`code`),
  KEY `idx_notification_template_channel` (`channel`),
  KEY `idx_notification_template_updated_by` (`updated_by`),
  CONSTRAINT `fk_notification_template_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通知模板';

-- ----------------------------------------------------------------------------
-- 19. 业务配置
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_config` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key` VARCHAR(64) NOT NULL COMMENT '配置键，唯一',
  `config_value` TEXT NOT NULL COMMENT '配置值',
  `value_type` VARCHAR(20) NOT NULL COMMENT '值类型：字符串 / 整数 / 小数 / JSON',
  `description` VARCHAR(200) DEFAULT NULL COMMENT '说明',
  `updated_by` BIGINT DEFAULT NULL COMMENT '最后修改人，外键 → sys_user.id',
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_config_key` (`config_key`),
  KEY `idx_sys_config_updated_by` (`updated_by`),
  CONSTRAINT `fk_sys_config_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务配置';

-- ============================================================================
-- 建表结束：共 19 张表
-- ============================================================================
