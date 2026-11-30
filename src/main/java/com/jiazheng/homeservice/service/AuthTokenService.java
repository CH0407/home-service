package com.jiazheng.homeservice.service;

/**
 * Token 签发服务。
 */
public interface AuthTokenService {

    /**
     * 为指定用户签发 Token。
     *
     * @param userId 用户 ID，写入 sub
     * @param role   角色，写入 role
     * @return Token 与过期信息
     */
    IssuedToken issue(Long userId, String role);

    /**
     * 签发结果。expiresIn 单位为秒，expiresAt 为 ISO-8601 时间。
     */
    record IssuedToken(String token, long expiresIn, String expiresAt) {
    }
}
