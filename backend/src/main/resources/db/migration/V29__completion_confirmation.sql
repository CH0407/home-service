ALTER TABLE service_order
    ADD COLUMN completion_submitted_at DATETIME(6) DEFAULT NULL COMMENT '服务人员提交完成时间' AFTER completed_at;

ALTER TABLE service_order DROP CHECK ck_service_order_status;
ALTER TABLE service_order
    ADD CONSTRAINT ck_service_order_status CHECK (
        status IN ('PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE', 'COMPLETION_PENDING',
                   'COMPLETED', 'CANCELLED', 'REJECTED')
    );

ALTER TABLE order_operation_log DROP CHECK ck_order_operation_log_from_status;
ALTER TABLE order_operation_log
    ADD CONSTRAINT ck_order_operation_log_from_status CHECK (from_status IS NULL OR from_status IN
        ('PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE', 'COMPLETION_PENDING',
         'COMPLETED', 'CANCELLED', 'REJECTED'));

ALTER TABLE order_operation_log DROP CHECK ck_order_operation_log_to_status;
ALTER TABLE order_operation_log
    ADD CONSTRAINT ck_order_operation_log_to_status CHECK (to_status IS NULL OR to_status IN
        ('PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE', 'COMPLETION_PENDING',
         'COMPLETED', 'CANCELLED', 'REJECTED'));
