package com.anime.backend.controller;

import com.anime.backend.common.Result;
import com.anime.backend.entity.User;
import com.anime.backend.service.SmsCodeService;
import com.anime.backend.service.UserService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户接口
 * - POST /api/user/send-code 发送验证码（打印在控制台，模拟短信）
 * - POST /api/user/register  注册（带 code 则走手机验证码）
 * - POST /api/user/login     登录（带 phone+code 走验证码登录，否则用户名+密码）
 * - GET  /api/user/check     登录态检查（前端据此决定跳注册页还是进主页）
 * - POST /api/user/logout    退出
 * - GET  /api/user/me        当前用户信息
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final SmsCodeService smsCodeService;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RegisterReq {
        private String username;
        private String password;
        private String phone;
        private String code; // 手机验证码，老前端不传则走原流程
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class LoginReq {
        private String username;
        private String password;
        private String phone;
        private String code; // 传了就按手机号+验证码登录
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SendCodeReq {
        private String phone;
    }

    /** 模拟短信：生成验证码打印到后端控制台 */
    @PostMapping("/send-code")
    public Result<?> sendCode(@RequestBody SendCodeReq req) {
        smsCodeService.sendCode(req.getPhone());
        return Result.ok("验证码已生成，请查看后端控制台");
    }

    @PostMapping("/register")
    public Result<?> register(@RequestBody RegisterReq req) {
        return Result.ok(userService.register(req.getUsername(), req.getPassword(), req.getPhone(), req.getCode()));
    }

    @PostMapping("/login")
    public Result<?> login(@RequestBody LoginReq req) {//自动把前端传送的json变成Java对象
        // 带 code 走手机号验证码登录；不带则保持原来的用户名+密码登录
        if (req.getCode() != null && !req.getCode().isBlank()) {
            return Result.ok(userService.loginByPhone(req.getPhone(), req.getCode()));
        }
        return Result.ok(userService.login(req.getUsername(), req.getPassword()));
    }

    /**
     * 登录态检查：前端启动时调这个。
     * data.loggedIn=true -> 直接进入主页；false -> 跳注册/登录页。
     * 这正是需求里"未登录跳注册页、已登录进页面"的后端判定依据。
     */
    @GetMapping("/check")
    public Result<?> check(@RequestHeader(value = "token", required = false) String token) {
        User user = userService.currentUser(token);
        return Result.ok(Map.of("loggedIn", user != null, "user", user == null ? "" : user.getUsername()));
    }

    @GetMapping("/me")
    public Result<?> me(@RequestHeader(value = "token", required = false) String token) {
        User user = userService.currentUser(token);
        if (user == null) {
            return Result.unauthorized();
        }
        return Result.ok(user);
    }

    @PostMapping("/logout")
    public Result<?> logout(@RequestHeader(value = "token", required = false) String token) {
        userService.logout(token);
        return Result.ok();
    }
}
