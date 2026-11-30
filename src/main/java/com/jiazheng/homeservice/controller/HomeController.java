package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.service.AppointmentService;
import com.jiazheng.homeservice.service.NotificationService;
import com.jiazheng.homeservice.service.ServiceItemService;
import com.jiazheng.homeservice.service.ServiceOrderService;
import com.jiazheng.homeservice.service.StatisticsService;
import com.jiazheng.homeservice.service.StaffService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 首页（公开）、工作台、数据统计控制器
 */
@Controller
public class HomeController {

    private final StaffService staffService;
    private final ServiceItemService itemService;
    private final ServiceOrderService orderService;
    private final AppointmentService appointmentService;
    private final StatisticsService statisticsService;
    private final NotificationService notificationService;

    public HomeController(StaffService staffService,
                          ServiceItemService itemService,
                          ServiceOrderService orderService,
                          AppointmentService appointmentService,
                          StatisticsService statisticsService,
                          NotificationService notificationService) {
        this.staffService = staffService;
        this.itemService = itemService;
        this.orderService = orderService;
        this.appointmentService = appointmentService;
        this.statisticsService = statisticsService;
        this.notificationService = notificationService;
    }

    /** 公开网站首页：无需登录即可浏览服务项目与服务团队；管理员不可访问用户端首页 */
    @GetMapping({"/", "/index"})
    public String index(HttpSession session, Model model) {
        Object loginUser = session.getAttribute("loginUser");
        if (loginUser instanceof User user && "ADMIN".equals(user.getRole())) {
            return "redirect:/admin";
        }
        model.addAttribute("staffCount", staffService.count());
        model.addAttribute("itemCount", itemService.count());
        model.addAttribute("orderCount", orderService.count());
        model.addAttribute("featuredItems", itemService.listActive().stream().limit(6).toList());
        model.addAttribute("teamStaff", staffService.listActive().stream().limit(6).toList());
        model.addAttribute("activeNav", "home");
        return "index";
    }

    /** 登录后的管理工作台 */
    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        model.addAttribute("staffCount", staffService.count());
        model.addAttribute("itemCount", itemService.count());
        model.addAttribute("orderCount", orderService.count());
        model.addAttribute("appointmentCount", appointmentService.count());
        model.addAttribute("pendingAppointmentCount", appointmentService.countByStatus("待确认"));
        model.addAttribute("revenue", statisticsService.totalRevenue());
        model.addAttribute("recentOrders", orderService.findRecent());
        model.addAttribute("recentAppointments", appointmentService.findRecent());
        Object loginUser = session.getAttribute("loginUser");
        if (loginUser instanceof User user) {
            model.addAttribute("recentNotifications", notificationService.listRecent(user.getId()));
        }
        model.addAttribute("activeNav", "dashboard");
        return "dashboard";
    }

    /** 数据统计看板 */
    @GetMapping("/statistics")
    public String statistics(Model model) {
        model.addAttribute("orderCount", statisticsService.orderCount());
        model.addAttribute("completedCount", statisticsService.completedCount());
        model.addAttribute("totalRevenue", statisticsService.totalRevenue());
        model.addAttribute("averageOrderAmount", statisticsService.averageOrderAmount());
        model.addAttribute("completionRate", statisticsService.completionRate());
        model.addAttribute("statusDistribution", statisticsService.statusDistribution());
        model.addAttribute("categoryDistribution", statisticsService.categoryDistribution());
        model.addAttribute("monthlyRevenue", statisticsService.monthlyRevenue());
        model.addAttribute("topItems", statisticsService.topItems());
        model.addAttribute("activeNav", "statistics");
        return "statistics";
    }
}
