package com.homeservice.dto.response;

import com.homeservice.entity.ServiceCategory;

/** 服务分类响应。 */
public record CategoryResponse(Long id, String name, Integer sortOrder, Boolean enabled, String iconUrl) {

    public static CategoryResponse from(ServiceCategory category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getSortOrder(),
                category.getEnabled(), category.getIconUrl());
    }
}
