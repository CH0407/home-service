-- =====================================================================
-- V7__staff_ranking.sql · 服务人员排名基础表（纯增量）
-- 依据：docs/10-服务人员权重排名规则.md、docs/11-服务人员排名实施计划.md
-- 约定：InnoDB / utf8mb4 / utf8mb4_0900_ai_ci；与 V1 保持一致。
-- 说明：
--   1. 本脚本不修改 V1__init.sql，不清空、不重建任何已有表；
--   2. 「成交」口径为已完成订单，即 service_order.status = 'COMPLETED'；
--   3. ranking_config 默认值使用 INSERT IGNORE，重复执行不会报错，也不会覆盖已有配置。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. staff_profiles · 服务人员认证档案
-- ---------------------------------------------------------------------
CREATE TABLE staff_profiles (
    id                     BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id                BIGINT      NOT NULL COMMENT '关联账号（sys_user.id）',
    identity_verified      TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '身份认证：0未认证/1已认证',
    qualification_verified TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '从业资质认证：0未认证/1已认证',
    created_at             DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at             DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_profiles_user (user_id),
    KEY idx_staff_profiles_verified (identity_verified, qualification_verified),
    CONSTRAINT fk_staff_profiles_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_staff_profiles_identity CHECK (identity_verified IN (0, 1)),
    CONSTRAINT ck_staff_profiles_qualification CHECK (qualification_verified IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员认证档案';

-- ---------------------------------------------------------------------
-- 2. staff_scores · 服务人员当前排名得分
-- ---------------------------------------------------------------------
CREATE TABLE staff_scores (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT       NOT NULL COMMENT '关联账号（sys_user.id）',
    score       DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '综合得分 0.00-100.00',
    level       VARCHAR(20)  NOT NULL DEFAULT 'IMPROVING' COMMENT 'EXCELLENT/GOOD/PASS/IMPROVING',
    detail_json JSON         DEFAULT NULL COMMENT '分项明细（Q/R/A/P 等）',
    frozen      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否冻结：0否/1是',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_scores_user (user_id),
    KEY idx_staff_scores_level_score (level, score),
    KEY idx_staff_scores_frozen_score (frozen, score),
    CONSTRAINT fk_staff_scores_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_staff_scores_score CHECK (score >= 0 AND score <= 100),
    CONSTRAINT ck_staff_scores_level CHECK (level IN ('EXCELLENT', 'GOOD', 'PASS', 'IMPROVING')),
    CONSTRAINT ck_staff_scores_frozen CHECK (frozen IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员排名得分';

-- ---------------------------------------------------------------------
-- 3. score_history · 排名得分变更历史（只追加）
-- ---------------------------------------------------------------------
CREATE TABLE score_history (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT       NOT NULL COMMENT '关联账号（sys_user.id）',
    old_score  DECIMAL(5,2) DEFAULT NULL COMMENT '变更前得分，首次生成时为空',
    new_score  DECIMAL(5,2) NOT NULL COMMENT '变更后得分 0.00-100.00',
    reason     VARCHAR(255) NOT NULL COMMENT '变更原因',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '与 created_at 相同，本表只追加',
    PRIMARY KEY (id),
    KEY idx_score_history_user_created (user_id, created_at),
    CONSTRAINT fk_score_history_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_score_history_old CHECK (old_score IS NULL OR (old_score >= 0 AND old_score <= 100)),
    CONSTRAINT ck_score_history_new CHECK (new_score >= 0 AND new_score <= 100)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员排名得分历史';

-- ---------------------------------------------------------------------
-- 4. ranking_config · 排名参数配置
-- ---------------------------------------------------------------------
CREATE TABLE ranking_config (
    config_key   VARCHAR(64)  NOT NULL COMMENT '配置键',
    config_value VARCHAR(255) NOT NULL COMMENT '配置值',
    updated_by   BIGINT       DEFAULT NULL COMMENT '最后更新人（逻辑引用 sys_user.id）',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (config_key),
    KEY idx_ranking_config_updated (updated_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员排名参数配置';

-- 默认参数：与 docs/10 第十节保持一致；INSERT IGNORE 保证重复执行不报错、不覆盖已有值
INSERT IGNORE INTO ranking_config (config_key, config_value) VALUES
    ('weight_quality', '0.55'),
    ('weight_reliability', '0.30'),
    ('weight_qualification', '0.15'),
    ('rating_prior_mean', '3.5'),
    ('rating_prior_count', '5'),
    ('volume_cap', '30'),
    ('risk_penalty_cap', '30'),
    ('level_excellent_threshold', '85'),
    ('level_good_threshold', '70'),
    ('level_pass_threshold', '60'),
    ('rating_window_days', '180'),
    ('rating_half_life_days', '90'),
    ('formal_min_reviews', '10'),
    ('newcomer_protection_days', '90'),
    ('newcomer_exposure_stage1', '0.15'),
    ('newcomer_exposure_stage2', '0.10'),
    ('newcomer_exposure_stage3', '0.05'),
    ('exploration_rate', '0.05');
