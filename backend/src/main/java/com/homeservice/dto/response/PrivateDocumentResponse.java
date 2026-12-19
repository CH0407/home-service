package com.homeservice.dto.response;

public record PrivateDocumentResponse(Long id, String accessUrl, long expiresInSeconds) {
}
