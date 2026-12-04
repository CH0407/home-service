package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.response.ItemPublicResponse;
import com.homeservice.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 公开服务项目。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class ServiceItemController {

    private final CatalogService catalogService;

    @GetMapping("/service-items")
    public ApiResponse<PageResult<ItemPublicResponse>> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(catalogService.listPublicItems(category, categoryId, keyword, sort, page, pageSize));
    }

    @GetMapping("/service-items/{id}")
    public ApiResponse<ItemPublicResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.getPublicItem(id));
    }
}
