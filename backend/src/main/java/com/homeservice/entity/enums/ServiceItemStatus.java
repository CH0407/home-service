package com.homeservice.entity.enums;

/** service_item.status：服务项目发布审核状态。 */
public enum ServiceItemStatus {
    /** 草稿：服务人员已创建，尚未提交审核。 */
    DRAFT,
    /** 待审核：已提交，等待管理员审核。 */
    PENDING_REVIEW,
    /** 已驳回：审核未通过，可修改后重新提交。 */
    REJECTED,
    /** 上架，可展示可下单。 */
    ON_SALE,
    /** 下架，只影响新下单，不影响历史订单履约。 */
    OFF_SHELF
}
