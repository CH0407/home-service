package com.homeservice.dto.response;

import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.PricingType;

/**
 * 公开服务项目响应：只暴露展示字段，不包含审核与归属信息。
 *
 * <p>服务人员只返回等级（{@code staffLevel}），不返回精确分数，避免反推排名公式。</p>
 */
public record ItemPublicResponse(
        Long id,
        Long categoryId,
        String category,
        String name,
        String summary,
        Integer priceFen,
        String unit,
        PricingType pricingType,
        Integer minQuantity,
        Integer maxQuantity,
        Integer areaPerHour,
        Integer extraDurationMinutes,
        Integer durationMinutes,
        String description,
        String coverUrl,
        ServiceItemStatus status,
        Integer salesCount,
        ScoreLevel staffLevel
) {

    public static ItemPublicResponse from(ServiceItem item, String categoryName, ScoreLevel staffLevel) {
        return new ItemPublicResponse(item.getId(), item.getCategoryId(), categoryName, item.getName(),
                item.getSummary(), item.getPriceFen(), item.getUnit(), item.getPricingType(),
                item.getMinQuantity(), item.getMaxQuantity(), item.getAreaPerHour(),
                item.getExtraDurationMinutes(), item.getDurationMinutes(),
                item.getDescription(), item.getCoverUrl(), item.getStatus(), item.getSalesCount(), staffLevel);
    }
}
