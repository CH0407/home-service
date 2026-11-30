package com.jiazheng.homeservice.exception;

/**
 * 统一业务错误码。
 *
 * <p>码段遵循 RULES：1xxxx 参数错误、2xxxx 未登录/无权限、4xxxx 业务拒绝、5xxxx 服务端异常。
 * 每个错误码必须同步登记在 docs/error-codes.md。</p>
 */
public enum ErrorCode {

    /** 请求参数校验失败 */
    VALIDATION_FAILED(10001, "参数校验失败", 400),

    /** 登录失败：用户不存在、密码错误、账号不可用统一使用该码，避免账号枚举 */
    LOGIN_FAILED(20001, "用户名或密码错误", 401),

    /** 注册时用户名已存在 */
    USERNAME_EXISTS(40001, "用户名已被注册", 409),

    /** 注册时手机号已存在 */
    PHONE_EXISTS(40002, "手机号已被注册", 409),

    /** 并发注册时唯一约束冲突的兜底提示 */
    DUPLICATE_ACCOUNT(40003, "用户名或手机号已被注册", 409),

    /** 未预期的服务端异常 */
    SERVER_ERROR(50001, "服务器繁忙，请稍后重试", 500);

    private final int code;
    private final String message;
    private final int httpStatus;

    ErrorCode(int code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
