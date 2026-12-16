package com.homeservice.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 开始服务请求：现场照片必填，1-3 张，须为已上传图片地址。 */
public record OrderStartRequest(
        @NotEmpty(message = "开始服务必须上传现场照片")
        @Size(max = 3, message = "现场照片最多 3 张")
        List<@Size(max = 255, message = "图片地址长度不能超过 255") String> photos
) {
}
