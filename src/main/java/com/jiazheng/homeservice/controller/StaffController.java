package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.Staff;
import com.jiazheng.homeservice.service.StaffService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 服务人员控制器
 */
@Controller
@RequestMapping("/staffs")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    /** 列表 + 多条件分页查询 */
    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "serviceType", required = false) String serviceType,
                       @RequestParam(value = "status", required = false) String status,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        model.addAttribute("staffPage", staffService.search(keyword, serviceType, status, page));
        model.addAttribute("keyword", keyword);
        model.addAttribute("serviceType", serviceType);
        model.addAttribute("status", status);
        model.addAttribute("activeNav", "staff");
        return "staff/list";
    }

    /** 新增表单 */
    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("staff", new Staff());
        model.addAttribute("activeNav", "staff");
        return "staff/form";
    }

    /** 编辑表单 */
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("staff", staffService.findById(id));
        model.addAttribute("activeNav", "staff");
        return "staff/form";
    }

    /** 保存（新增 / 修改） */
    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("staff") Staff staff, BindingResult result,
                       Model model, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("activeNav", "staff");
            return "staff/form";
        }
        staffService.save(staff);
        redirectAttributes.addFlashAttribute("success", "服务人员信息保存成功");
        return "redirect:/staffs";
    }

    /** 删除 */
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            staffService.delete(id);
            redirectAttributes.addFlashAttribute("success", "删除成功");
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：该服务人员存在关联订单，请先处理相关订单");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：" + e.getMessage());
        }
        return "redirect:/staffs";
    }
}
