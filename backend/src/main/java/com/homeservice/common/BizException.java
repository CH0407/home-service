package com.homeservice.common;

/**
 * 业务异常：携带错误码，由全局异常处理器统一转换为 ApiResponse。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(String message) {
        this(40000, message);
    }

    public int getCode() {
        return code;
    }
}
