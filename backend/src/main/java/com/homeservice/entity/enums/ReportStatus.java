package com.homeservice.entity.enums;

/** evaluation_report.status：评价举报处理状态。 */
public enum ReportStatus {
    /** 待处理。 */
    PENDING,
    /** 举报成立：对应评价不计入服务人员评分统计。 */
    VALID,
    /** 举报不成立：对应评价正常计入。 */
    INVALID
}
