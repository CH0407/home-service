-- =====================================================================
-- V22__notification_service_item_link.sql · 站内通知关联类型扩展（纯增量）
-- 说明：服务项目审核通过/驳回时通知项目所属服务人员，related_type 新增 SERVICE_ITEM。
-- =====================================================================

ALTER TABLE notification DROP CHECK ck_notification_related_type;

ALTER TABLE notification
    ADD CONSTRAINT ck_notification_related_type
        CHECK (related_type IS NULL OR related_type IN ('ORDER', 'APPLICATION', 'COMPLAINT', 'SERVICE_ITEM'));
