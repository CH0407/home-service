package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.response.StatisticsOverviewResponse;
import com.homeservice.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 经营看板。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    @GetMapping("/statistics/overview")
    public ApiResponse<StatisticsOverviewResponse> overview() {
        return ApiResponse.ok(statisticsService.overview());
    }
}
