package com.homeservice.entity.enums;

/** 服务项目计价类型；金额和排期时长必须使用同一计价规则。 */
public enum PricingType {
    /** 固定套餐：单价 × 份数，时长 × 份数。 */
    FIXED,
    /** 按小时：购买小时数，时长等于小时数。 */
    HOURLY,
    /** 按面积：单价 × 面积，时长按每小时可服务面积估算。 */
    AREA,
    /** 按件：单价 × 件数，时长使用首件 + 追加件数。 */
    PIECE,
    /** 询价项目：不能直接进入标准下单流程。 */
    QUOTE
}
