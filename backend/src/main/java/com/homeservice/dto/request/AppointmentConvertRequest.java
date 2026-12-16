package com.homeservice.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * 预约转订单请求。
 *
 * <p>允许客户在转换时补选服务项目（itemId 为空则沿用预约原项目），
 * 可选指派服务人员（staffId 为空则转出的待确认订单由管理员派单），
 * 上门时间由前端按时段起点预填并允许调整，提交后按正常下单规则校验。</p>
 */
public record AppointmentConvertRequest(
        Long itemId,

        Long staffId,

        @NotNull(message = "上门时间不能为空")
        LocalDateTime serviceStartAt
) {
}
