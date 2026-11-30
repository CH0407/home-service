package com.jiazheng.homeservice.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.ui.Model;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：统一跳转到友好的错误页面
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务校验类异常（如数据不存在） */
    @ExceptionHandler(IllegalArgumentException.class)
    public String handleIllegalArgument(IllegalArgumentException e, Model model,
                                        HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        model.addAttribute("status", 400);
        model.addAttribute("error", e.getMessage() == null ? "请求的数据不存在或参数不合法" : e.getMessage());
        return "error";
    }

    /** 数据完整性异常（如唯一约束冲突） */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public String handleDataIntegrity(DataIntegrityViolationException e, Model model,
                                      HttpServletResponse response) {
        log.warn("数据完整性异常：{}", e.getMessage());
        response.setStatus(HttpServletResponse.SC_CONFLICT);
        model.addAttribute("status", 409);
        model.addAttribute("error", "数据保存失败：存在重复数据或关联数据冲突，请检查后重试");
        return "error";
    }

    /** 请求参数类型不匹配（如 ID 传入了非数字） */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public String handleTypeMismatch(MethodArgumentTypeMismatchException e, Model model,
                                     HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        model.addAttribute("status", 400);
        model.addAttribute("error", "请求参数格式不正确，请检查后重试");
        return "error";
    }

    /** 页面或资源不存在 */
    @ExceptionHandler(NoResourceFoundException.class)
    public String handleNotFound(NoResourceFoundException e, Model model,
                                 HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        model.addAttribute("status", 404);
        model.addAttribute("error", "您访问的页面不存在或已被移除");
        return "error";
    }

    /** 不支持的请求方式 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public String handleMethodNotSupported(HttpRequestMethodNotSupportedException e, Model model,
                                           HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        model.addAttribute("status", 405);
        model.addAttribute("error", "该操作不支持当前的请求方式，请返回页面重试");
        return "error";
    }

    /** 兜底异常 */
    @ExceptionHandler(Exception.class)
    public String handleException(Exception e, HttpServletRequest request, Model model,
                                  HttpServletResponse response) {
        log.error("访问 {} 发生异常", request.getRequestURI(), e);
        response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        model.addAttribute("status", 500);
        model.addAttribute("error", "服务器开小差了，请稍后重试或返回首页");
        return "error";
    }
}
