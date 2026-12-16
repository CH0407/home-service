package com.homeservice.dto.request;

import com.homeservice.entity.enums.ComplaintType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 提交投诉请求；证据图片可不传，传则最多 3 张。 */
public record ComplaintCreateRequest(
        @NotNull(message = "投诉类型不能为空")
        ComplaintType type,

        @NotBlank(message = "投诉内容不能为空")
        @Size(max = 1000, message = "投诉内容长度不能超过 1000")
        String description,

        @Size(max = 3, message = "证据图片最多 3 张")
        List<@Size(max = 255, message = "图片地址长度不能超过 255") String> images
) {
}
