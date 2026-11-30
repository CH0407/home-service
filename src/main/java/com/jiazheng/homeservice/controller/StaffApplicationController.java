package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.StaffApplication;
import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.service.StaffApplicationService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

/**
 * 用户端：家政人员入驻申请与申请进度查询
 */
@Controller
public class StaffApplicationController {

    private final StaffApplicationService applicationService;

    public StaffApplicationController(StaffApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /** 入驻申请表单 */
    @GetMapping("/apply")
    public String form(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User user = (User) session.getAttribute("loginUser");
        Optional<StaffApplication> latest = applicationService.currentApplication(user.getId());
        if (latest.isPresent()) {
            String status = latest.get().getStatus();
            if (StaffApplicationService.STATUS_PENDING.equals(status)
                    || StaffApplicationService.STATUS_APPROVED.equals(status)) {
                redirectAttributes.addFlashAttribute("error", "您已有有效申请（" + status + "），无需重复提交");
                return "redirect:/my-application";
            }
        }

        StaffApplication application = new StaffApplication();
        application.setName(user.getNickname());
        application.setPhone(user.getPhone());
        model.addAttribute("applicationForm", application);
        addOptions(model);
        model.addAttribute("activeNav", "apply");
        return "staff-application/form";
    }

    /** 提交入驻申请 */
    @PostMapping("/apply")
    public String submit(@Valid @ModelAttribute("applicationForm") StaffApplication application,
                         BindingResult result, HttpSession session, Model model,
                         RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            addOptions(model);
            model.addAttribute("activeNav", "apply");
            return "staff-application/form";
        }
        User user = (User) session.getAttribute("loginUser");
        try {
            applicationService.submit(user, application);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/my-application";
        }
        redirectAttributes.addFlashAttribute("success", "入驻申请已提交，请等待管理员审核");
        return "redirect:/my-application";
    }

    /** 我的入驻申请：当前状态与全部申请历史 */
    @GetMapping("/my-application")
    public String myApplication(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loginUser");
        model.addAttribute("applications", applicationService.history(user.getId()));
        model.addAttribute("currentApplication",
                applicationService.currentApplication(user.getId()).orElse(null));
        model.addAttribute("activeNav", "apply");
        return "staff-application/my";
    }

    private void addOptions(Model model) {
        model.addAttribute("serviceTypes", StaffApplicationService.SERVICE_TYPES);
        model.addAttribute("genders", StaffApplicationService.GENDERS);
    }
}
