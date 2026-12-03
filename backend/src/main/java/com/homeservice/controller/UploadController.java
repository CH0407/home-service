package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.response.UploadResponse;
import com.homeservice.service.ImageUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 图片上传入口。 */
@RestController
@RequestMapping("/api")
@Profile("!standalone")
@RequiredArgsConstructor
public class UploadController {

    private final ImageUploadService imageUploadService;

    @PostMapping("/uploads/image")
    public ApiResponse<UploadResponse> uploadImage(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(imageUploadService.upload(file));
    }
}
