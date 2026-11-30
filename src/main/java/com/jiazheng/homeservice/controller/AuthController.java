package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

/**
 * 登录 / 注册 / 退出控制器
 */
@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /** 登录页 */
    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "required", required = false) String required,
                            @RequestParam(value = "logout", required = false) String logout,
                            Model model) {
        if (required != null) {
            model.addAttribute("error", "请先登录后再访问该功能");
        }
        if (logout != null) {
            model.addAttribute("success", "您已安全退出登录");
        }
        model.addAttribute("activeNav", "login");
        return "auth/login";
    }

    /** 提交登录 */
    @PostMapping("/login")
    public String login(@RequestParam(value = "username", required = false) String username,
                        @RequestParam(value = "password", required = false) String password,
                        HttpSession session, Model model) {
        Optional<User> loginUser = userService.login(username, password);
        if (loginUser.isEmpty()) {
            model.addAttribute("error", "用户名或密码错误，请检查后重试");
            model.addAttribute("username", username);
            model.addAttribute("activeNav", "login");
            return "auth/login";
        }

        User user = loginUser.get();
        session.setAttribute("loginUser", user);

        boolean isAdmin = "ADMIN".equals(user.getRole());
        Object target = session.getAttribute("redirectAfterLogin");
        session.removeAttribute("redirectAfterLogin");
        if (target instanceof String path && path.startsWith("/") && !path.startsWith("//")
                && (!isAdmin || path.startsWith("/admin"))) {
            return "redirect:" + path;
        }
        // 角色分流：管理员直接进入管理后台，普通用户进入工作台
        return isAdmin ? "redirect:/admin" : "redirect:/dashboard";
    }

    /** 注册页 */
    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("user", new User());
        model.addAttribute("activeNav", "register");
        return "auth/register";
    }

    /** 提交注册：校验通过后自动登录 */
    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("user") User user, BindingResult result,
                           @RequestParam(value = "confirmPassword", required = false) String confirmPassword,
                           HttpSession session, Model model) {
        if (StringUtils.hasText(user.getUsername()) && userService.usernameExists(user.getUsername())) {
            result.rejectValue("username", "duplicate", "该用户名已被注册，请更换一个");
        }
        if (!StringUtils.hasText(confirmPassword)) {
            result.rejectValue("password", "confirm.required", "请再次输入密码进行确认");
        } else if (!confirmPassword.equals(user.getPassword())) {
            result.rejectValue("password", "confirm.mismatch", "两次输入的密码不一致");
        }
        if (result.hasErrors()) {
            model.addAttribute("activeNav", "register");
            return "auth/register";
        }

        User saved = userService.register(user);
        session.setAttribute("loginUser", saved);
        return "redirect:/dashboard";
    }

    /** 退出登录 */
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login?logout";
    }
}
