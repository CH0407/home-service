package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 新增/修改地址簿请求。 */
public record AddressRequest(
        @NotBlank(message = "联系人不能为空")
        @Size(max = 50, message = "联系人长度不能超过 50")
        String contactName,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确")
        String contactPhone,

        @NotBlank(message = "省市区不能为空")
        @Size(max = 100, message = "省市区长度不能超过 100")
        String region,

        @NotBlank(message = "详细地址不能为空")
        @Size(max = 200, message = "详细地址长度不能超过 200")
        String detail,

        Boolean isDefault,

        @Size(max = 200, message = "备注长度不能超过 200")
        String remark
) {
}
