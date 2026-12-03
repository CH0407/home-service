-- 服务项目发布审核：草稿、待审核、已驳回、上架、下架五态，
-- 并记录归属服务人员、提交/审核时间与驳回理由。
ALTER TABLE service_item
    DROP CHECK ck_service_item_status;

ALTER TABLE service_item
    MODIFY COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ON_SALE'
        COMMENT 'DRAFT/PENDING_REVIEW/REJECTED/ON_SALE/OFF_SHELF',
    ADD COLUMN owner_staff_id BIGINT NULL COMMENT '创建草稿的服务人员ID' AFTER status,
    ADD COLUMN reject_reason VARCHAR(200) NULL COMMENT '审核驳回理由' AFTER owner_staff_id,
    ADD COLUMN submitted_at DATETIME NULL COMMENT '提交审核时间' AFTER reject_reason,
    ADD COLUMN reviewed_at DATETIME NULL COMMENT '审核时间' AFTER submitted_at,
    ADD COLUMN reviewed_by BIGINT NULL COMMENT '审核人账号ID' AFTER reviewed_at,
    ADD KEY idx_service_item_owner_status (owner_staff_id, status),
    ADD CONSTRAINT fk_service_item_owner FOREIGN KEY (owner_staff_id) REFERENCES staff (id);

ALTER TABLE service_item
    ADD CONSTRAINT ck_service_item_status
        CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'REJECTED', 'ON_SALE', 'OFF_SHELF'));
