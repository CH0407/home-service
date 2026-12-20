package com.homeservice.dto.response;

/** 数据查看模块的可展示列定义。 */
public record DataColumnResponse(String key, String label, String type, boolean sortable) {
}
