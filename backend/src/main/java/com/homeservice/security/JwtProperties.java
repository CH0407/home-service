package com.homeservice.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置，对应 application.yml 的 app.jwt。
 * secret 只从环境变量注入，仓库中的默认值仅用于本地开发。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    private String secret;

    /** Token 有效期（分钟），默认 120。 */
    private long expirationMinutes = 120;
}
