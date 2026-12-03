package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.EvaluationCreateRequest;
import com.homeservice.dto.response.EvaluationResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.EvaluationService;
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

/** 评价：买家创建，公开列表按服务人员维度查询。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;

    @PostMapping("/orders/{id}/evaluations")
    public ApiResponse<EvaluationResponse> create(@AuthenticationPrincipal AuthUser user,
                                                  @PathVariable Long id,
                                                  @Valid @RequestBody EvaluationCreateRequest request) {
        return ApiResponse.ok(evaluationService.create(user, id, request));
    }

    @GetMapping("/staff/{id}/evaluations")
    public ApiResponse<PageResult<EvaluationResponse>> listByStaff(
            @PathVariable Long id,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(evaluationService.listByStaff(id, page, pageSize));
    }
}
