-- =====================================================================
-- V5 · 评价表（P1，字段口径见 docs/03-数据库设计.md 2.14）
-- 一单一评：order_id 唯一；评分 1-5；内容 500 字；可选图片与匿名。
-- =====================================================================
CREATE TABLE evaluation (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id     BIGINT       NOT NULL COMMENT '订单，一单一评',
    user_id      BIGINT       NOT NULL COMMENT '评价人（订单买家）',
    staff_id     BIGINT       DEFAULT NULL COMMENT '被评价服务人员',
    rating       TINYINT      NOT NULL COMMENT '评分 1-5',
    content      VARCHAR(500) DEFAULT NULL COMMENT '评价内容',
    image_urls   TEXT         DEFAULT NULL COMMENT '评价图片 URL 列表（JSON 数组）',
    is_anonymous TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否匿名展示',
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '评价时间',
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_evaluation_order_id (order_id),
    KEY idx_evaluation_staff_created (staff_id, created_at),
    KEY idx_evaluation_user (user_id),
    CONSTRAINT fk_evaluation_order FOREIGN KEY (order_id) REFERENCES service_order (id),
    CONSTRAINT fk_evaluation_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_evaluation_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT ck_evaluation_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务评价';
