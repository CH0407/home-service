package com.homeservice.common;

import org.springframework.http.HttpStatus;

/**
 * 业务异常：携带错误码与 HTTP 状态，由全局异常处理器统一转换为 ApiResponse。
 */
public class BizException extends RuntimeException {

    private final int code;
    private final HttpStatus status;

    public BizException(int code, String message) {
        this(code, message, HttpStatus.BAD_REQUEST);
    }

    public BizException(int code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public BizException(String message) {
        this(40000, message);
    }

    public int getCode() {
        return code;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
