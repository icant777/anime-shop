package com.anime.backend.controller;

import com.anime.backend.common.Result;
import com.anime.backend.service.MerchantService;
import com.anime.backend.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 商家端接口：我的店铺、商品上下架、新增类目。需商家角色(role=2)。 */
@RestController
@RequestMapping("/api/merchant")
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantService service;
    private final AuthUtil auth;

    private Long requireSeller() {
        Long uid = auth.requireUserId();
        Integer role = auth.currentRole();
        if (role == null || (role != 2 && role != 3)) throw new com.anime.backend.common.BizException(403, "需要商家权限");
        return uid;
    }

    /**
     * 买家自助申请成为卖家：只要登录即可，不能走 requireSeller（买家还没商家权限）。
     * 申请成功后 user.role 变 2 并自动建好店铺，前端把 sg_role 改成 2 就能进店铺页。
     */
    @PostMapping("/apply")
    public Result<?> apply(@RequestBody(required = false) Map<String, Object> body) {
        Long uid = auth.requireUserId();
        String shopName = body == null || body.get("shopName") == null ? null : body.get("shopName").toString();
        return Result.ok(service.apply(uid, shopName));
    }

    @GetMapping("/home")
    public Result<?> home() { return Result.ok(service.myHome(requireSeller())); }

    @PostMapping("/goods")
    public Result<?> addGoods(@RequestBody Map<String, Object> body) { return Result.ok(service.addMyGoods(requireSeller(), body)); }

    @PostMapping("/goods/{id}/toggle")
    public Result<?> toggleGoods(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        Integer status = body == null || body.get("status") == null ? null : Integer.valueOf(body.get("status").toString());
        service.toggleMyGoods(requireSeller(), id, status);
        return Result.ok();
    }

    @PostMapping("/categories")
    public Result<?> addCategory(@RequestBody Map<String, Object> body) { return Result.ok(service.addCategory(requireSeller(), body)); }

    @GetMapping("/categories")
    public Result<?> categories() { requireSeller(); return Result.ok(service.categories()); }
}
