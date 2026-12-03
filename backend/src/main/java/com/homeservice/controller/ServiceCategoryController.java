package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.response.CategoryResponse;
import com.homeservice.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 公开服务分类。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class ServiceCategoryController {

    private final CatalogService catalogService;

    @GetMapping("/service-categories")
    public ApiResponse<List<CategoryResponse>> list() {
        return ApiResponse.ok(catalogService.listCategories());
    }
}
