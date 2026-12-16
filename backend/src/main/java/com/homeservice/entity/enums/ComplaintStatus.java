package com.homeservice.entity.enums;

/** complaints.status：投诉工单状态。 */
public enum ComplaintStatus {
    /** 待处理：客户刚提交，客服尚未受理。 */
    PENDING,
    /** 处理中：客服已受理，正在核实与给出解决方案。 */
    PROCESSING,
    /** 已解决：已给出解决方案并按补偿方式执行。 */
    RESOLVED,
    /** 已关闭：重复、无效或客户主动撤销。 */
    CLOSED
}
