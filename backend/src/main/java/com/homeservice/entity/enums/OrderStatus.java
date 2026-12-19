package com.homeservice.entity.enums;

/** service_order.status：订单状态（先接单后支付），见 docs/03-数据库.md 5.2。 */
public enum OrderStatus {
    /** 待确认：已下单，等待服务人员/管理员接单。 */
    PENDING_CONFIRM,
    /** 已确认：已接单；支付成功/失败都保持本状态。 */
    CONFIRMED,
    /** 服务中：服务人员已到现场并上传现场照片，服务进行中。 */
    IN_SERVICE,
    /** 服务人员已提交完成，等待客户确认或 24 小时后自动确认。 */
    COMPLETION_PENDING,
    /** 已完成（终态）。 */
    COMPLETED,
    /** 已取消（终态）。 */
    CANCELLED,
    /** 已拒绝（终态；改派后由管理员重新流转到 PENDING_CONFIRM）。 */
    REJECTED
}
