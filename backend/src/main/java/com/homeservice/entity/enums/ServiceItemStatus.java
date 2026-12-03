package com.homeservice.entity.enums;

/** service_item.status：服务项目上下架状态。 */
public enum ServiceItemStatus {
    /** 上架，可展示可下单。 */
    ON_SALE,
    /** 下架，只影响新下单，不影响历史订单履约。 */
    OFF_SHELF
}
