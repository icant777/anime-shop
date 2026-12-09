package com.anime.backend.controller;

import com.anime.backend.common.Result;
import com.anime.backend.service.AdminExtService;
import com.anime.backend.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 管理端扩展接口：封用户、下架视频/商品、发券、发活动。全部需管理员权限。 */
@RestController
@RequestMapping("/api/admin-ext")
@RequiredArgsConstructor
public class AdminExtController {

    private final AdminExtService service;
    private final AuthUtil auth;

    // ---- 用户 ----
    @GetMapping("/users")
    public Result<?> users() { auth.requireAdminId(); return Result.ok(service.listUsers()); }

    @PostMapping("/users/{id}/toggle-ban")
    public Result<?> toggleBan(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        auth.requireAdminId();
        Integer status = body == null || body.get("status") == null ? null : Integer.valueOf(body.get("status").toString());
        return Result.ok(service.toggleBan(id, status));
    }

    // ---- 视频 ----
    @GetMapping("/videos")
    public Result<?> videos() { auth.requireAdminId(); return Result.ok(service.allVideos()); }

    @PostMapping("/videos/{id}/toggle")
    public Result<?> toggleVideo(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        auth.requireAdminId();
        boolean on = body != null && Boolean.parseBoolean(String.valueOf(body.get("on")));
        if (on) service.restoreVideo(id); else service.takeDownVideo(id);
        return Result.ok();
    }

    // ---- 商品 ----
    @PostMapping("/goods/{id}/toggle")
    public Result<?> toggleGoods(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        auth.requireAdminId();
        boolean on = body != null && Boolean.parseBoolean(String.valueOf(body.get("on")));
        if (on) service.restoreGoods(id); else service.takeDownGoods(id);
        return Result.ok();
    }

    // ---- 优惠券 ----
    @GetMapping("/coupons")
    public Result<?> coupons() { auth.requireAdminId(); return Result.ok(service.allCoupons()); }

    @PostMapping("/coupons")
    public Result<?> publishCoupon(@RequestBody Map<String, Object> body) {
        auth.requireAdminId();
        return Result.ok(service.publishCoupon(body));
    }

    // ---- 活动 ----
    @GetMapping("/activities")
    public Result<?> activities() { auth.requireAdminId(); return Result.ok(service.allActivities()); }

    @PostMapping("/activities")
    public Result<?> publishActivity(@RequestBody Map<String, Object> body) {
        Long adminId = auth.requireAdminId();
        return Result.ok(service.publishActivity(body, adminId));
    }

    @PostMapping("/activities/{id}/toggle")
    public Result<?> toggleActivity(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        auth.requireAdminId();
        service.takeDownActivity(id);
        return Result.ok();
    }

    // ---- 首页公开：进行中的活动（不需管理员） ----
    @GetMapping("/public/activities")
    public Result<?> activeActivities() { return Result.ok(service.activeActivities()); }
}
