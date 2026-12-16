package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.ComplaintCreateRequest;
import com.homeservice.dto.response.ComplaintResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.ComplaintService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 客户侧投诉：对已完成订单或已取消且已支付的订单发起售后投诉。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class ComplaintController {

    private final ComplaintService complaintService;

    @PostMapping("/orders/{id}/complaints")
    public ApiResponse<ComplaintResponse> create(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                 @Valid @RequestBody ComplaintCreateRequest request) {
        return ApiResponse.ok(complaintService.create(user, id, request));
    }

    /** 我提交的投诉记录。 */
    @GetMapping("/me/complaints")
    public ApiResponse<PageResult<ComplaintResponse>> mine(@AuthenticationPrincipal AuthUser user,
                                                           @RequestParam(required = false) Integer page,
                                                           @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(complaintService.listMine(user, page, pageSize));
    }
}
