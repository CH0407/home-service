package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.ServiceOrder;
import com.jiazheng.homeservice.service.ServiceItemService;
import com.jiazheng.homeservice.service.ServiceOrderService;
import com.jiazheng.homeservice.service.StaffService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 用户订单控制器
 */
@Controller
@RequestMapping("/orders")
public class ServiceOrderController {

    private final ServiceOrderService orderService;
    private final ServiceItemService itemService;
    private final StaffService staffService;

    public ServiceOrderController(ServiceOrderService orderService,
                                  ServiceItemService itemService,
                                  StaffService staffService) {
        this.orderService = orderService;
        this.itemService = itemService;
        this.staffService = staffService;
    }

    /** 列表 + 多条件分页查询 */
    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "status", required = false) String status,
                       @RequestParam(value = "startDate", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                       @RequestParam(value = "endDate", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        model.addAttribute("orderPage",
                orderService.search(keyword, status, startDate, endDate, page));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("statuses", ServiceOrderService.ORDER_STATUSES);
        model.addAttribute("activeNav", "order");
        return "order/list";
    }

    /** 新增表单（支持带 itemId 预选服务项目） */
    @GetMapping("/new")
    public String createForm(@RequestParam(value = "itemId", required = false) Long itemId,
                             Model model) {
        ServiceOrder order = new ServiceOrder();
        // 默认预约时间为明天上午 9 点
        order.setServiceTime(LocalDateTime.of(LocalDate.now().plusDays(1), LocalTime.of(9, 0)));
        if (itemId != null) {
            itemService.listActive().stream()
                    .filter(item -> item.getId().equals(itemId))
                    .findFirst()
                    .ifPresent(order::setItem);
        }
        model.addAttribute("order", order);
        prepareForm(model);
        return "order/form";
    }

    /** 编辑表单 */
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("order", orderService.findById(id));
        prepareForm(model);
        return "order/form";
    }

    /** 保存（新增 / 修改） */
    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("order") ServiceOrder order, BindingResult result,
                       @RequestParam(value = "itemId", required = false) Long itemId,
                       @RequestParam(value = "staffId", required = false) Long staffId,
                       Model model, RedirectAttributes redirectAttributes) {
        if (itemId == null) {
            result.rejectValue("item", "NotNull", "请选择服务项目");
        } else {
            order.setItem(itemService.findById(itemId));
        }
        if (staffId != null) {
            order.setStaff(staffService.findById(staffId));
        }
        if (result.hasErrors()) {
            prepareForm(model);
            return "order/form";
        }
        orderService.save(order);
        redirectAttributes.addFlashAttribute("success", "订单保存成功");
        return "redirect:/orders";
    }

    /** 快捷更新订单状态 */
    @PostMapping("/status/{id}")
    public String updateStatus(@PathVariable Long id, @RequestParam("status") String status,
                               RedirectAttributes redirectAttributes) {
        try {
            orderService.updateStatus(id, status);
            redirectAttributes.addFlashAttribute("success", "订单状态已更新为「" + status + "」");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "状态更新失败：" + e.getMessage());
        }
        return "redirect:/orders";
    }

    /** 删除 */
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            orderService.delete(id);
            redirectAttributes.addFlashAttribute("success", "删除成功");
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：订单存在关联数据，无法删除");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：" + e.getMessage());
        }
        return "redirect:/orders";
    }

    /** 表单下拉数据准备 */
    private void prepareForm(Model model) {
        model.addAttribute("items", itemService.listActive());
        model.addAttribute("staffs", staffService.listActive());
        model.addAttribute("activeNav", "order");
    }
}
