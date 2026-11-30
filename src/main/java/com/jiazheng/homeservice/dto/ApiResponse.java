package com.jiazheng.homeservice.dto;

/**
 * 统一接口返回结构：code / message / data。
 *
 * @param <T> data 的业务类型
 */
public record ApiResponse<T>(int code, String message, T data) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    public static <T> ApiResponse<T> failure(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
