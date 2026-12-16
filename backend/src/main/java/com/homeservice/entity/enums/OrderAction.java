package com.homeservice.entity.enums;

/** order_operation_log.action：订单轨迹动作。 */
public enum OrderAction {
    /** 下单。 */
    CREATE,
    /** 确认接单。 */
    CONFIRM,
    /** 开始服务（必须上传现场照片）。 */
    START,
    /** 拒绝订单。 */
    REJECT,
    /** 支付（含成功/失败记录）。 */
    PAY,
    /** 签到（P1）。 */
    CHECK_IN,
    /** 签退（P1）。 */
    CHECK_OUT,
    /** 改约。 */
    RESCHEDULE,
    /** 改派。 */
    REASSIGN,
    /** 取消。 */
    CANCEL,
    /** 完成服务。 */
    COMPLETE
}
