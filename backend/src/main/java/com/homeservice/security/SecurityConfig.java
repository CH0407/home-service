package com.homeservice.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * 无状态 JWT 安全配置。
 *
 * <p>公开白名单与 docs/api-permissions.md、docs/05-接口清单.md 保持一致：
 * 注册/登录、服务分类与项目浏览、人员浏览无需登录；审计日志仅超级管理员；
 * 其余管理端接口要求 ADMIN/SUPER_ADMIN，业务接口要求登录。</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtService jwtService;
    private final TokenBlacklist tokenBlacklist;
    private final PermissionAuthorityResolver permissionAuthorityResolver;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationFilter jwtAuthenticationFilter =
                new JwtAuthenticationFilter(jwtService, tokenBlacklist, permissionAuthorityResolver);
        http
                // 安全响应头：禁止 MIME 嗅探、禁止被嵌入框架、限制资源来源
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.deny())
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; frame-ancestors 'none'; object-src 'none'; base-uri 'self'"))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN))
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000)))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 健康检查与认证入口
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/register", "/api/auth/login",
                                "/api/v1/auth/register", "/api/v1/auth/login",
                                "/api/v1/auth/accounts", "/api/v1/auth/tokens",
                                "/api/v1/auth/phone-codes").permitAll()
                        // 支付渠道服务端回调：必须验签 + 幂等（EX-04）
                        .requestMatchers(HttpMethod.POST, "/api/v1/payments/callback").permitAll()
                        // 服务人员专属「我的项目」需登录，避免被公开项目通配规则放行后由方法级鉴权返回 403
                        .requestMatchers(HttpMethod.GET, "/api/v1/service-items/mine").authenticated()
                        // 公开浏览：分类、上架项目、已公开人员
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/service-categories",
                                "/api/v1/service-items",
                                "/api/v1/service-items/**",
                                "/api/v1/staff",
                                "/api/v1/staff/**").permitAll()
                        // 上传后的图片允许匿名访问（浏览器 img 标签无法携带 Token）
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                        // 私有材料使用短时签名 URL，仍需校验 expires/signature
                        .requestMatchers(HttpMethod.GET, "/api/v1/private-files/**").permitAll()
                        // 审计日志与账号授权仅超级管理员（docs/04 · 2.5）
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/audit-logs/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/v1/admin/accounts/**", "/api/v1/admin/permissions")
                        .hasRole("SUPER_ADMIN")
                        // 其余管理端接口
                        .requestMatchers("/api/v1/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        // 经营统计仅管理员；工作台登录用户均可访问（前端用户工作台依赖）
                        .requestMatchers(HttpMethod.GET, "/api/v1/statistics/**")
                        .hasAnyRole("ADMIN", "SUPER_ADMIN")
                        // 其余接口需登录
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
