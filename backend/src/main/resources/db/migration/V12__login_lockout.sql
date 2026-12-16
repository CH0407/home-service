-- =====================================================================
-- V12__login_lockout.sql · 登录失败锁定（纯增量）
-- 依据：docs/06-测试报告.md 安全加固要求
-- 说明：
--   1. 不修改 V1–V11，不清空、不重建任何已有表；
--   2. 同一账号连续失败 5 次锁定 10 分钟，成功登录后清零；
--   3. 已有账号默认 login_fail_count = 0、locked_until = NULL，不影响现有数据。
-- =====================================================================

ALTER TABLE sys_user
    ADD COLUMN login_fail_count INT NOT NULL DEFAULT 0 COMMENT '连续登录失败次数' AFTER session_version,
    ADD COLUMN locked_until DATETIME DEFAULT NULL COMMENT '登录锁定截止时间' AFTER login_fail_count;
