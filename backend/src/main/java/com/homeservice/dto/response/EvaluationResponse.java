package com.homeservice.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** 评价响应：不包含手机号、地址等隐私字段。 */
public record EvaluationResponse(
        Long id,
        Long orderId,
        Long staffId,
        Integer rating,
        String content,
        List<String> imageUrls,
        Boolean anonymous,
        LocalDateTime createdAt
) {
}
