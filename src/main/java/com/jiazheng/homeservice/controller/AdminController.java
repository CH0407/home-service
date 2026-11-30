package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.AuditLog;
import com.jiazheng.homeservice.entity.StaffApplication;
import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.service.AdminStatisticsService;
import com.jiazheng.homeservice.service.AuditLogService;
import com.jiazheng.homeservice.service.StaffApplicationService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 管理端：家政人员入驻申请审核与审核日志
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final StaffApplicationService applicationService;
    private final AuditLogService auditLogService;
    private final AdminStatisticsService adminStatisticsService;

    public AdminController(StaffApplicationService applicationService,
                           AuditLogService auditLogService,
                           AdminStatisticsService adminStatisticsService) {
        this.applicationService = applicationService;
        this.auditLogService = auditLogService;
        this.adminStatisticsService = adminStatisticsService;
    }

    /** 管理员专属首页：仅展示审核权限范围内的统计数据、待办与操作动态 */
    @GetMapping({"", "/"})
    public String index(Model model) {
        Page<StaffApplication> pendingPage = applicationService.search(
                null, StaffApplicationService.STATUS_PENDING, 1);
        model.addAttribute("pendingApplications", pendingPage.getContent());
        model.addAttribute("pendingCount",
                applicationService.countByStatus(StaffApplicationService.STATUS_PENDING));
        model.addAttribute("approvedCount",
                applicationService.countByStatus(StaffApplicationService.STATUS_APPROVED));
        model.addAttribute("rejectedCount",
                applicationService.countByStatus(StaffApplicationService.STATUS_REJECTED));
        model.addAttribute("totalCount", applicationService.count());
        model.addAttribute("recentLogs", auditLogService.findRecent());
        model.addAttribute("reviewStatusDistribution", adminStatisticsService.reviewStatusDistribution());
        model.addAttribute("monthlyReviewTrend", adminStatisticsService.monthlyReviewTrend());
        model.addAttribute("activeNav", "adminHome");
        return "admin/dashboard";
    }

    /** 入驻申请审核列表：多条件分页查询 */
    @GetMapping("/applications")
    public String applications(@RequestParam(value = "keyword", required = false) String keyword,
                               @RequestParam(value = "status", required = false) String status,
                               @RequestParam(value = "page", defaultValue = "1") int page,
                               Model model) {
        model.addAttribute("applicationPage", applicationService.search(keyword, status, page));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("statuses", StaffApplicationService.STATUSES);
        model.addAttribute("pendingCount", applicationService.countByStatus(StaffApplicationService.STATUS_PENDING));
        model.addAttribute("approvedCount", applicationService.countByStatus(StaffApplicationService.STATUS_APPROVED));
        model.addAttribute("rejectedCount", applicationService.countByStatus(StaffApplicationService.STATUS_REJECTED));
        model.addAttribute("totalCount", applicationService.count());
        model.addAttribute("activeNav", "adminApps");
        return "admin/applications";
    }

    /** 申请详情：完整提交信息 + 该申请的审核日志 */
    @GetMapping("/applications/{id}")
    public String detail(@PathVariable Long id, Model model) {
        StaffApplication application = applicationService.findById(id);
        User applicant = application.getUser();
        model.addAttribute("applicationDetail", application);
        model.addAttribute("applicantUsername", applicant != null ? applicant.getUsername() : "未知用户");
        model.addAttribute("applicantNickname",
                applicant != null && applicant.getNickname() != null ? applicant.getNickname() : "未设置昵称");
        model.addAttribute("logs", auditLogService.findByTarget(
                StaffApplicationService.TARGET_TYPE, id));
        model.addAttribute("activeNav", "adminApps");
        return "admin/application-detail";
    }

    /** 通过审核 */
    @PostMapping("/applications/{id}/approve")
    public String approve(@PathVariable Long id,
                          @RequestParam(value = "note", required = false) String note,
                          HttpSession session, RedirectAttributes redirectAttributes) {
        User admin = (User) session.getAttribute("loginUser");
        try {
            StaffApplication application = applicationService.approve(id, admin, note);
            redirectAttributes.addFlashAttribute("success",
                    "已通过「" + application.getName() + "」的入驻申请，申请人已获得服务人员权限并展示接单");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/applications";
    }

    /** 驳回申请 */
    @PostMapping("/applications/{id}/reject")
    public String reject(@PathVariable Long id,
                         @RequestParam(value = "note", required = false) String note,
                         HttpSession session, RedirectAttributes redirectAttributes) {
        User admin = (User) session.getAttribute("loginUser");
        try {
            StaffApplication application = applicationService.reject(id, admin, note);
            redirectAttributes.addFlashAttribute("success",
                    "已驳回「" + application.getName() + "」的入驻申请，并已通知申请人");
            return "redirect:/admin/applications";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/applications/" + id;
        }
    }

    /** 批量通过 / 批量驳回：逐条复用单条审核流程，二次确认由前端完成 */
    @PostMapping("/applications/batch")
    public String batch(@RequestParam(value = "ids", required = false) List<Long> ids,
                        @RequestParam("action") String action,
                        @RequestParam(value = "note", required = false) String note,
                        HttpSession session, RedirectAttributes redirectAttributes) {
        User admin = (User) session.getAttribute("loginUser");
        if (ids == null || ids.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "请先勾选需要审核的申请");
            return "redirect:/admin/applications";
        }
        try {
            StaffApplicationService.BatchResult result = "reject".equals(action)
                    ? applicationService.batchReject(ids, admin, note)
                    : applicationService.batchApprove(ids, admin, note);
            String label = "reject".equals(action) ? "驳回" : "通过";
            String message = "批量" + label + "完成：成功 " + result.success() + " 条";
            if (result.failed() > 0) {
                message += "，失败 " + result.failed() + " 条（状态已变更的申请不重复审核）";
            }
            redirectAttributes.addFlashAttribute("success", message);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/applications";
    }

    /** 审核操作日志：可按操作人 / 操作类型 / 申请人检索 */
    @GetMapping("/logs")
    public String logs(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        Page<AuditLog> logPage = auditLogService.search(keyword, page);
        model.addAttribute("logPage", logPage);
        model.addAttribute("keyword", keyword);
        model.addAttribute("recentLogs", auditLogService.findRecent());
        model.addAttribute("activeNav", "adminLogs");
        return "admin/logs";
    }

    /** 无管理员权限提示页（HTTP 403） */
    @GetMapping("/access-denied")
    public String accessDenied(Model model, HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        model.addAttribute("status", 403);
        model.addAttribute("error", "您没有管理员权限，无法访问该页面");
        return "error";
    }
}
