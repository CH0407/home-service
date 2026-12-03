package com.homeservice.dto.response;

import com.homeservice.entity.enums.OrderStatus;

import java.util.List;

/** 经营看板概览，字段与前端 StatisticsView 对齐。 */
public record StatisticsOverviewResponse(
        long orderCount,
        long completedCount,
        long revenueFen,
        long avgOrderFen,
        int completeRate,
        List<StatusCount> statusDistribution,
        List<CategoryCount> categoryDistribution,
        List<MonthlyRevenue> monthlyRevenue,
        List<TopItem> topItems
) {

    public record StatusCount(OrderStatus status, long count) {
    }

    public record CategoryCount(String category, long count) {
    }

    public record MonthlyRevenue(String month, long amountFen) {
    }

    public record TopItem(String name, int salesCount) {
    }
}
