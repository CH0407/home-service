package com.homeservice.dto.response;

import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ServiceItemStatus;

import java.time.LocalDateTime;

/** 服务项目响应，含分类名称与发布审核信息。 */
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
        Long ownerStaffId,
        String rejectReason,
        LocalDateTime submittedAt,
        LocalDateTime reviewedAt,
        Integer salesCount
) {

    public static ItemResponse from(ServiceItem item, String categoryName) {
        return new ItemResponse(item.getId(), item.getCategoryId(), categoryName, item.getName(),
                item.getSummary(), item.getPriceFen(), item.getUnit(), item.getDurationMinutes(),
                item.getDescription(), item.getCoverUrl(), item.getStatus(), item.getOwnerStaffId(),
                item.getRejectReason(), item.getSubmittedAt(), item.getReviewedAt(), item.getSalesCount());
    }
}
