package com.homeservice.dto.response;

import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ServiceItemStatus;

/** 公开服务项目响应：只暴露展示字段，不包含审核与归属信息。 */
public record ItemPublicResponse(
        Long id,
        Long categoryId,
        String category,
        String name,
        String summary,
        Integer priceFen,
        String unit,
        Integer durationMinutes,
        String description,
        String coverUrl,
        ServiceItemStatus status,
        Integer salesCount
) {

    public static ItemPublicResponse from(ServiceItem item, String categoryName) {
        return new ItemPublicResponse(item.getId(), item.getCategoryId(), categoryName, item.getName(),
                item.getSummary(), item.getPriceFen(), item.getUnit(), item.getDurationMinutes(),
                item.getDescription(), item.getCoverUrl(), item.getStatus(), item.getSalesCount());
    }
}
