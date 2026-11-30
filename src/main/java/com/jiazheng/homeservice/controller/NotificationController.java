package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 站内通知中心
 */
@Controller
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** 通知列表 */
    @GetMapping("/notifications")
    public String list(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loginUser");
        model.addAttribute("notifications", notificationService.listFor(user.getId()));
        model.addAttribute("unreadCount", notificationService.countUnread(user.getId()));
        model.addAttribute("activeNav", "notification");
        return "notifications";
    }

    /** 全部标记为已读 */
    @PostMapping("/notifications/read-all")
    public String readAll(HttpSession session, RedirectAttributes redirectAttributes) {
        User user = (User) session.getAttribute("loginUser");
        int count = notificationService.markAllRead(user.getId());
        redirectAttributes.addFlashAttribute("success", count > 0 ? "已将 " + count + " 条通知标记为已读" : "暂无未读通知");
        return "redirect:/notifications";
    }
}
