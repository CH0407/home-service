package com.homeservice.dto.response;

import java.util.List;

/** 管理端数据查看与导出支持的数据类型元信息。 */
public record DataDatasetResponse(
        String code,
        String name,
        String description,
        String searchHint,
        String timeLabel,
        long maxExportRows,
        String defaultSortBy,
        String defaultSortOrder,
        List<DataColumnResponse> columns,
        List<DataOptionResponse> statusOptions) {
}
