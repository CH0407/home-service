package com.jiazheng.homeservice.interceptor;

import com.jiazheng.homeservice.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 用户端界面拦截器：管理员访问普通用户端页面时统一回到管理后台，
 * 保证用户界面与管理界面在路由层面彻底隔离。
 */
public class UserOnlyInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        HttpSession session = request.getSession(false);
        Object loginUser = session == null ? null : session.getAttribute("loginUser");
        if (loginUser instanceof User user && "ADMIN".equals(user.getRole())) {
            response.sendRedirect(request.getContextPath() + "/admin");
            return false;
        }
        return true;
    }
}
