package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.ServiceItemRequest;
import com.homeservice.dto.response.ItemResponse;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.ItemWorkflowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 服务人员侧服务项目发布：草稿、修改、提交审核。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class ServiceItemWorkflowController {

    private final ItemWorkflowService itemWorkflowService;

    /** 服务人员查看自己发布的项目（草稿、待审核、已驳回、上架、下架）。 */
    @GetMapping("/service-items/mine")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<PageResult<ItemResponse>> listMine(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) ServiceItemStatus status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(itemWorkflowService.listMine(user, status, category, categoryId, keyword, page, pageSize));
    }

    @PostMapping("/service-items/drafts")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<ItemResponse> createDraft(@AuthenticationPrincipal AuthUser user,
                                                 @Valid @RequestBody ServiceItemRequest request) {
        return ApiResponse.ok(itemWorkflowService.createDraft(user, request));
    }

    @PutMapping("/service-items/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<ItemResponse> updateDraft(@AuthenticationPrincipal AuthUser user,
                                                 @PathVariable Long id,
                                                 @Valid @RequestBody ServiceItemRequest request) {
        return ApiResponse.ok(itemWorkflowService.updateDraft(user, id, request));
    }

    @PostMapping("/service-items/{id}/submission")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<ItemResponse> submit(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(itemWorkflowService.submit(user, id));
    }
}
