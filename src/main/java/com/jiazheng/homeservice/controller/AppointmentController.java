package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.Appointment;
import com.jiazheng.homeservice.service.AppointmentService;
import com.jiazheng.homeservice.service.ServiceItemService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/**
 * 预约记录控制器
 */
@Controller
@RequestMapping("/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final ServiceItemService itemService;

    public AppointmentController(AppointmentService appointmentService,
                                 ServiceItemService itemService) {
        this.appointmentService = appointmentService;
        this.itemService = itemService;
    }

    /** 列表 + 多条件分页查询 */
    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "status", required = false) String status,
                       @RequestParam(value = "serviceDate", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate serviceDate,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        model.addAttribute("appointmentPage",
                appointmentService.search(keyword, status, serviceDate, page));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("serviceDate", serviceDate);
        model.addAttribute("activeNav", "appointment");
        return "appointment/list";
    }

    /** 新增表单（支持从首页带 itemId 预选服务项目） */
    @GetMapping("/new")
    public String createForm(@RequestParam(value = "itemId", required = false) Long itemId,
                             Model model) {
        Appointment appointment = new Appointment();
        // 默认预约日期为明天
        appointment.setServiceDate(LocalDate.now().plusDays(1));
        if (itemId != null) {
            itemService.listActive().stream()
                    .filter(item -> item.getId().equals(itemId))
                    .findFirst()
                    .ifPresent(appointment::setItem);
        }
        model.addAttribute("appointment", appointment);
        model.addAttribute("minDate", LocalDate.now().toString());
        prepareForm(model);
        return "appointment/form";
    }

    /** 预约提交结果页 */
    @GetMapping("/{id}/success")
    public String success(@PathVariable Long id, Model model) {
        model.addAttribute("appointment", appointmentService.findById(id));
        model.addAttribute("activeNav", "appointment");
        return "appointment/success";
    }

    /** 编辑表单 */
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("appointment", appointmentService.findById(id));
        prepareForm(model);
        return "appointment/form";
    }

    /** 保存（新增 / 修改） */
    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("appointment") Appointment appointment, BindingResult result,
                       @RequestParam(value = "itemId", required = false) Long itemId,
                       Model model, RedirectAttributes redirectAttributes) {
        if (itemId == null) {
            result.rejectValue("item", "NotNull", "请选择服务项目");
        } else {
            appointment.setItem(itemService.findById(itemId));
        }
        if (result.hasErrors()) {
            if (appointment.getId() == null) {
                model.addAttribute("minDate", LocalDate.now().toString());
            }
            prepareForm(model);
            return "appointment/form";
        }
        boolean isNew = appointment.getId() == null;
        Appointment saved = appointmentService.save(appointment);
        if (isNew) {
            return "redirect:/appointments/" + saved.getId() + "/success";
        }
        redirectAttributes.addFlashAttribute("success", "预约记录保存成功");
        return "redirect:/appointments";
    }

    /** 删除 */
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            appointmentService.delete(id);
            redirectAttributes.addFlashAttribute("success", "删除成功");
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：预约记录存在关联数据，无法删除");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：" + e.getMessage());
        }
        return "redirect:/appointments";
    }

    /** 表单下拉数据准备 */
    private void prepareForm(Model model) {
        model.addAttribute("items", itemService.listActive());
        model.addAttribute("activeNav", "appointment");
    }
}
