package com.homeservice.dto.response;

import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ServiceItemStatus;

/** 服务项目响应，含分类名称。 */
public record ItemResponse(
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

    public static ItemResponse from(ServiceItem item, String categoryName) {
        return new ItemResponse(item.getId(), item.getCategoryId(), categoryName, item.getName(),
                item.getSummary(), item.getPriceFen(), item.getUnit(), item.getDurationMinutes(),
                item.getDescription(), item.getCoverUrl(), item.getStatus(), item.getSalesCount());
    }
}
