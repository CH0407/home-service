package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.ServiceItem;
import com.jiazheng.homeservice.service.ServiceItemService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 服务项目控制器
 */
@Controller
@RequestMapping("/items")
public class ServiceItemController {

    private final ServiceItemService itemService;

    public ServiceItemController(ServiceItemService itemService) {
        this.itemService = itemService;
    }

    /** 列表 + 多条件分页查询 */
    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "category", required = false) String category,
                       @RequestParam(value = "status", required = false) String status,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        model.addAttribute("itemPage", itemService.search(keyword, category, status, page));
        model.addAttribute("keyword", keyword);
        model.addAttribute("category", category);
        model.addAttribute("status", status);
        model.addAttribute("activeNav", "item");
        return "item/list";
    }

    /** 新增表单 */
    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("item", new ServiceItem());
        model.addAttribute("activeNav", "item");
        return "item/form";
    }

    /** 编辑表单 */
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("item", itemService.findById(id));
        model.addAttribute("activeNav", "item");
        return "item/form";
    }

    /** 保存（新增 / 修改） */
    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("item") ServiceItem item, BindingResult result,
                       Model model, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("activeNav", "item");
            return "item/form";
        }
        itemService.save(item);
        redirectAttributes.addFlashAttribute("success", "服务项目保存成功");
        return "redirect:/items";
    }

    /** 删除 */
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            itemService.delete(id);
            redirectAttributes.addFlashAttribute("success", "删除成功");
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：该服务项目存在关联订单或预约，请先处理关联数据");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "删除失败：" + e.getMessage());
        }
        return "redirect:/items";
    }
}
