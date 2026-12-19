-- =====================================================================
-- V21__notification_business_link.sql · 站内通知业务联动字段（纯增量）
-- 说明：
--   1. notification 新增 related_type / related_id，记录通知关联的业务对象；
--   2. 关联关系为逻辑引用，不建物理外键，业务对象删除不影响历史通知；
--   3. 历史通知该两列保持 NULL，前端仅做已读处理、不跳转。
-- =====================================================================

ALTER TABLE notification
    ADD COLUMN related_type VARCHAR(30) DEFAULT NULL COMMENT '关联业务类型：ORDER/APPLICATION/COMPLAINT' AFTER template_code,
    ADD COLUMN related_id BIGINT DEFAULT NULL COMMENT '关联业务 ID（逻辑引用，不建外键）' AFTER related_type;

ALTER TABLE notification
    ADD CONSTRAINT ck_notification_related_type
        CHECK (related_type IS NULL OR related_type IN ('ORDER', 'APPLICATION', 'COMPLAINT'));
