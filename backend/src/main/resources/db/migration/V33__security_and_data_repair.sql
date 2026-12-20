-- =====================================================================
-- V33 · 安全与数据修复
-- 说明：
--   1. 扩展 staff_application.id_card 长度，用于存储 AES-256-GCM 密文
--      （密文格式 enc:v1:<base64>，历史明文由应用启动迁移任务加密）；
--   2. 清理历史遗留的 staff_scores.detail_json JSON null，统一为空对象，
--      避免信用详情接口读取空明细时异常。
-- =====================================================================

ALTER TABLE staff_application
    MODIFY COLUMN id_card VARCHAR(255) NOT NULL COMMENT '身份证号（AES-256-GCM 密文，兼容历史明文）';

UPDATE staff_scores
SET detail_json = JSON_OBJECT()
WHERE detail_json IS NOT NULL
  AND CAST(detail_json AS CHAR) = 'null';
