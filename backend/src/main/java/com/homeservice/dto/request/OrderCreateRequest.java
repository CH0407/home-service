package com.homeservice.dto.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** 创建订单请求。 */
public record OrderCreateRequest(
        @NotNull(message = "服务项目不能为空")
        Long itemId,

        @NotNull(message = "数量不能为空")
        @Min(value = 1, message = "数量至少为 1")
        @Max(value = 99, message = "数量最多为 99")
        Integer quantity,

        Long staffId,

        Long addressId,

        @NotBlank(message = "联系人不能为空")
        @Size(max = 50, message = "联系人长度不能超过 50")
        String contactName,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确")
        String contactPhone,

        @NotBlank(message = "服务地址不能为空")
        @Size(max = 255, message = "服务地址长度不能超过 255")
        String addressText,

        @NotNull(message = "上门时间不能为空")
        @Future(message = "上门时间必须晚于当前时间")
        LocalDateTime serviceStartAt,

        @Size(max = 500, message = "备注长度不能超过 500")
        String remark
) {
}
