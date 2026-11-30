package com.jiazheng.homeservice.interceptor;

import com.jiazheng.homeservice.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 管理员权限拦截器：仅 ADMIN 角色可访问管理端页面
 */
public class AdminInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        HttpSession session = request.getSession(false);
        Object loginUser = session == null ? null : session.getAttribute("loginUser");
        if (loginUser instanceof User user && "ADMIN".equals(user.getRole())) {
            return true;
        }
        response.sendRedirect(request.getContextPath() + "/admin/access-denied");
        return false;
    }
}
