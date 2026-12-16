package com.homeservice.entity.enums;

/**
 * complaints.compensation_type：补偿方式。
 *
 * <p>已完成订单不允许退款，售后通过投诉补偿闭环；补偿只记录方式与金额，实际打款走渠道。</p>
 */
public enum CompensationType {
    /** 不补偿。 */
    NONE,
    /** 线上现金红包补偿。 */
    RED_PACKET,
    /** 优惠券补偿。 */
    COUPON
}
