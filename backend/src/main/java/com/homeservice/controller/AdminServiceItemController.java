package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.ItemRejectRequest;
import com.homeservice.dto.request.ItemStatusRequest;
import com.homeservice.dto.request.ServiceItemRequest;
import com.homeservice.dto.response.ItemResponse;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.CatalogService;
import com.homeservice.service.ItemWorkflowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 管理端服务项目。 */
@RestController
@RequestMapping("/api/v1/admin")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminServiceItemController {

    private final CatalogService catalogService;
    private final ItemWorkflowService itemWorkflowService;

    /** 待审核列表：仅待审核状态，按提交时间从早到晚。 */
    @GetMapping("/service-items/pending")
    @PreAuthorize("hasAuthority('item:status')")
    public ApiResponse<PageResult<ItemResponse>> pending(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(itemWorkflowService.listPending(category, categoryId, keyword, page, pageSize));
    }

    /** 审核通过：待审核 → 上架。 */
    @PostMapping("/service-items/{id}/approval")
    @PreAuthorize("hasAuthority('item:status')")
    public ApiResponse<ItemResponse> approve(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(itemWorkflowService.approve(user, id));
    }

    /** 审核驳回：理由必填。 */
    @PostMapping("/service-items/{id}/rejection")
    @PreAuthorize("hasAuthority('item:status')")
    public ApiResponse<ItemResponse> reject(@AuthenticationPrincipal AuthUser user,
                                            @PathVariable Long id,
                                            @Valid @RequestBody ItemRejectRequest request) {
        return ApiResponse.ok(itemWorkflowService.reject(user, id, request.reason()));
    }

    @GetMapping("/service-items")
    @PreAuthorize("hasAnyAuthority('item:create','item:update','item:status','item:delete')")
    public ApiResponse<PageResult<ItemResponse>> list(
            @RequestParam(required = false) ServiceItemStatus status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(catalogService.listAdminItems(status, category, categoryId, keyword, page, pageSize));
    }

    @GetMapping("/service-items/{id}")
    @PreAuthorize("hasAnyAuthority('item:create','item:update','item:status','item:delete')")
    public ApiResponse<ItemResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.getAdminItem(id));
    }

    @PostMapping("/service-items")
    @PreAuthorize("hasAuthority('item:create')")
    public ApiResponse<ItemResponse> create(@Valid @RequestBody ServiceItemRequest request) {
        return ApiResponse.ok(catalogService.createItem(request));
    }

    @PutMapping("/service-items/{id}")
    @PreAuthorize("hasAuthority('item:update')")
    public ApiResponse<ItemResponse> update(@PathVariable Long id,
                                            @Valid @RequestBody ServiceItemRequest request) {
        return ApiResponse.ok(catalogService.updateItem(id, request));
    }

    @PatchMapping("/service-items/{id}/status")
    @PreAuthorize("hasAuthority('item:status')")
    public ApiResponse<ItemResponse> updateStatus(@PathVariable Long id,
                                                  @Valid @RequestBody ItemStatusRequest request) {
        return ApiResponse.ok(catalogService.updateStatus(id, request.status()));
    }

    @DeleteMapping("/service-items/{id}")
    @PreAuthorize("hasAuthority('item:delete')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        catalogService.deleteItem(id);
        return ApiResponse.ok();
    }
}
