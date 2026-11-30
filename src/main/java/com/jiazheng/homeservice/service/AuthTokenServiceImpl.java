package com.jiazheng.homeservice.service;

import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HS256 Token 签发实现。
 *
 * <p>Token 使用标准 JWT 三段式结构（header.payload.signature），payload 包含
 * sub（用户 ID）、role、iat、exp；签名密钥与有效期均来自配置，不写在源码中。</p>
 */
@Service
public class AuthTokenServiceImpl implements AuthTokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String JWT_ALGORITHM = "HS256";
    private static final String TOKEN_TYPE = "JWT";

    private final ObjectMapper objectMapper;
    private final byte[] secretBytes;
    private final long expirationMinutes;

    public AuthTokenServiceImpl(
            ObjectMapper objectMapper,
            @Value("${app.auth.token-secret}") String tokenSecret,
            @Value("${app.auth.token-expiration-minutes:120}") long expirationMinutes) {
        if (tokenSecret == null || tokenSecret.trim().length() < 32) {
            throw new IllegalStateException("app.auth.token-secret 未配置或长度不足 32 个字符");
        }
        if (expirationMinutes <= 0) {
            throw new IllegalStateException("app.auth.token-expiration-minutes 必须大于 0");
        }
        this.objectMapper = objectMapper;
        this.secretBytes = tokenSecret.getBytes(StandardCharsets.UTF_8);
        this.expirationMinutes = expirationMinutes;
    }

    @Override
    public IssuedToken issue(Long userId, String role) {
        Instant now = Instant.now();
        long issuedAt = now.getEpochSecond();
        long expiresAt = now.plusSeconds(expirationMinutes * 60).getEpochSecond();

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", JWT_ALGORITHM);
        header.put("typ", TOKEN_TYPE);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", String.valueOf(userId));
        payload.put("role", role);
        payload.put("iat", issuedAt);
        payload.put("exp", expiresAt);

        try {
            String encodedHeader = encode(objectMapper.writeValueAsBytes(header));
            String encodedPayload = encode(objectMapper.writeValueAsBytes(payload));
            String signingInput = encodedHeader + "." + encodedPayload;
            String signature = sign(signingInput);
            return new IssuedToken(
                    signingInput + "." + signature,
                    expirationMinutes * 60,
                    Instant.ofEpochSecond(expiresAt).toString()
            );
        } catch (Exception e) {
            // 不记录 payload 内容，避免任何敏感信息进入日志
            throw new IllegalStateException("Token 签发失败");
        }
    }

    private String encode(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private String sign(String signingInput) throws Exception {
        Mac mac = Mac.getInstance(HMAC_ALGORITHM);
        mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
        return encode(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
    }
}
