package com.homeservice.dto.request;

import com.homeservice.entity.enums.AppointmentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 创建/修改预约请求。 */
public record AppointmentRequest(
        @NotNull(message = "服务项目不能为空")
        Long itemId,

        @NotNull(message = "预约日期不能为空")
        LocalDate serviceDate,

        @NotBlank(message = "预约时段不能为空")
        @Size(max = 40, message = "预约时段长度不能超过 40")
        String timeSlot,

        AppointmentStatus status,

        @NotBlank(message = "联系人不能为空")
        @Size(max = 50, message = "联系人长度不能超过 50")
        String customerName,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确")
        String customerPhone,

        @NotBlank(message = "上门地址不能为空")
        @Size(max = 255, message = "上门地址长度不能超过 255")
        String address,

        @Size(max = 500, message = "备注长度不能超过 500")
        String note
) {
}
