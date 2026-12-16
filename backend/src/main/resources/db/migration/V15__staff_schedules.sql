-- =====================================================================
-- V15__staff_schedules.sql · 服务人员排班（纯增量）
-- 说明：
--   1. 一段排班 = 某人员某天的一个可约时间窗（start_time – end_time）；
--   2. 可约时段由“排班窗口按 booking.slot_minutes 切分 − 已被进行中订单占用”推导，
--      不额外落库时段表，避免排班调整后时段数据失真；
--   3. 唯一索引保证同一人员同一天同一开始时间不重复。
-- =====================================================================

CREATE TABLE staff_schedules (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    staff_id   BIGINT      NOT NULL COMMENT '服务人员 ID',
    work_date  DATE        NOT NULL COMMENT '排班日期',
    start_time TIME        NOT NULL COMMENT '可约开始时间',
    end_time   TIME        NOT NULL COMMENT '可约结束时间',
    created_at DATETIME(6) NOT NULL COMMENT '创建时间',
    updated_at DATETIME(6) NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_schedule_start (staff_id, work_date, start_time),
    KEY idx_staff_schedule_date (staff_id, work_date),
    CONSTRAINT fk_staff_schedule_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT ck_staff_schedule_time CHECK (end_time > start_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员排班';
