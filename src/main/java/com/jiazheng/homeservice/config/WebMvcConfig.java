package com.jiazheng.homeservice.config;

import com.jiazheng.homeservice.interceptor.AdminInterceptor;
import com.jiazheng.homeservice.interceptor.LoginInterceptor;
import com.jiazheng.homeservice.interceptor.UserOnlyInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：注册登录拦截器与管理员权限拦截器
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 登录拦截：先执行，未登录直接跳转登录页
        registry.addInterceptor(new LoginInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/", "/index",
                        "/login", "/register", "/logout",
                        "/api/v1/auth/**",
                        "/css/**", "/js/**", "/images/**",
                        "/error", "/favicon.ico"
                );

        // 用户端隔离：管理员不再进入普通用户端页面（含登录 / 注册入口）
        registry.addInterceptor(new UserOnlyInterceptor())
                .addPathPatterns(
                        "/login", "/register",
                        "/dashboard", "/statistics",
                        "/orders/**", "/appointments/**",
                        "/items/**", "/staffs/**",
                        "/notifications/**", "/apply", "/my-application"
                );

        // 管理员拦截：仅 ADMIN 角色可访问 /admin/**
        registry.addInterceptor(new AdminInterceptor())
                .addPathPatterns("/admin", "/admin/**")
                .excludePathPatterns("/admin/access-denied");
    }
}
