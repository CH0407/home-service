package com.jiazheng.homeservice.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 登录拦截器：未登录用户访问受保护页面时跳转到登录页
 */
public class LoginInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        HttpSession session = request.getSession();
        if (session.getAttribute("loginUser") != null) {
            return true;
        }

        // 记录登录前访问的页面，登录成功后自动跳回
        if ("GET".equalsIgnoreCase(request.getMethod())) {
            String uri = request.getRequestURI();
            String query = request.getQueryString();
            session.setAttribute("redirectAfterLogin", query == null ? uri : uri + "?" + query);
        }

        response.sendRedirect(request.getContextPath() + "/login?required");
        return false;
    }
}
