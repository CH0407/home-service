package com.homeservice.dto.request;

import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.StaffStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 服务人员新增/修改请求。 */
public record StaffRequest(
        @NotNull(message = "关联账号不能为空")
        Long userId,

        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名长度不能超过 50")
        String name,

        @NotNull(message = "性别不能为空")
        Gender gender,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确")
        String phone,

        @NotBlank(message = "服务类型不能为空")
        @Size(max = 100, message = "服务类型长度不能超过 100")
        String serviceType,

        @Min(value = 0, message = "从业年限不能为负数")
        Integer yearsOfExperience,

        @Size(max = 500, message = "自我介绍长度不能超过 500")
        String intro,

        StaffStatus status
) {
}
