package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.response.PrivateDocumentResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.PrivateDocumentService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class PrivateDocumentController {

    private final PrivateDocumentService service;

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PrivateDocumentResponse> upload(@AuthenticationPrincipal AuthUser user,
                                                       @NotNull @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(service.upload(user, file));
    }

    @GetMapping("/documents/{id}/access-url")
    public ApiResponse<PrivateDocumentResponse> accessUrl(@AuthenticationPrincipal AuthUser user,
                                                          @PathVariable Long id) {
        return ApiResponse.ok(service.accessUrl(user, id));
    }

    @GetMapping("/private-files/{id}")
    public ResponseEntity<FileSystemResource> read(@PathVariable Long id,
                                                   @RequestParam long expires,
                                                   @RequestParam String signature) {
        var file = service.readSigned(id, expires, signature);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header("Content-Disposition",
                        org.springframework.http.ContentDisposition.inline()
                                .filename(file.name(), java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "no-store")
                .body(new FileSystemResource(file.path()));
    }
}
