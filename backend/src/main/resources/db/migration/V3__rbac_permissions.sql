-- =====================================================================
-- V3__rbac_permissions.sql · 权限字典与管理员授权
-- 依据：docs/03-数据库设计.md 2.16 / 2.17、docs/04-权限.md
-- 约定：不建角色表/角色权限表；权限按账号授予，超级管理员按角色全量（交易类除外）。
-- =====================================================================

CREATE TABLE sys_permission (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    code        VARCHAR(64)  NOT NULL COMMENT '权限码，格式 模块:动作，如 item:update',
    name        VARCHAR(50)  NOT NULL COMMENT '权限名称',
    module      VARCHAR(30)  NOT NULL COMMENT '所属模块',
    type        VARCHAR(20)  NOT NULL COMMENT '菜单 / 操作 / 数据',
    description VARCHAR(200) DEFAULT NULL COMMENT '说明',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_permission_code (code),
    KEY idx_sys_permission_module (module),
    CONSTRAINT ck_sys_permission_type CHECK (type IN ('菜单', '操作', '数据'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='权限字典';

CREATE TABLE sys_user_permission (
    user_id       BIGINT   NOT NULL COMMENT '被授权账号',
    permission_id BIGINT   NOT NULL COMMENT '权限点',
    granted_by    BIGINT   DEFAULT NULL COMMENT '授权人',
    granted_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '授权时间',
    PRIMARY KEY (user_id, permission_id),
    KEY idx_sys_user_permission_permission (permission_id),
    CONSTRAINT fk_sup_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_sup_permission FOREIGN KEY (permission_id) REFERENCES sys_permission (id),
    CONSTRAINT fk_sup_granted_by FOREIGN KEY (granted_by) REFERENCES sys_user (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='账号与权限（多对多）';
