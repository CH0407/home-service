-- 管理员登记服务人员线下打款信息；不表示已接入自动转账。
ALTER TABLE staff_income_records
    ADD COLUMN payout_method VARCHAR(30) DEFAULT NULL COMMENT '线下打款方式' AFTER settled_at,
    ADD COLUMN payout_reference VARCHAR(100) DEFAULT NULL COMMENT '线下打款流水号' AFTER payout_method;
