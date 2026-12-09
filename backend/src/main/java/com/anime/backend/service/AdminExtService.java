package com.anime.backend.service;

import com.anime.backend.common.BizException;
import com.anime.backend.entity.*;
import com.anime.backend.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 管理端扩展：封用户、下架视频/商品、发布优惠券、发布/管理活动。
 * 与 AdminService 分开，避免把原来的基础 CRUD 改乱。
 */
@Service
@RequiredArgsConstructor
public class AdminExtService {

    private final UserMapper userMapper;
    private final UserVideoMapper videoMapper;
    private final GoodsMapper goodsMapper;
    private final CouponTemplateMapper couponMapper;
    private final ActivityMapper activityMapper;

    // ============ 用户封禁 ============

    /** 封禁/解封普通用户：status 2=禁用 1=正常，禁止对管理员操作 */
    @Transactional(rollbackFor = Exception.class)
    public User toggleBan(Long userId, Integer status) {
        User u = userMapper.selectById(userId);
        if (u == null) throw new BizException("用户不存在");
        if (Integer.valueOf(3).equals(u.getRole())) throw new BizException("不能封禁管理员账号");
        if (status == null) status = (u.getStatus() != null && u.getStatus() == 1) ? 2 : 1;
        u.setStatus(status);
        userMapper.updateById(u);
        u.setPasswordHash(null);
        return u;
    }

    /** 仅列普通买家/商家，供管理后台展示 */
    public List<User> listUsers() {
        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>()
                .ne(User::getRole, 3).orderByDesc(User::getId));
        users.forEach(u -> u.setPasswordHash(null));
        return users;
    }

    // ============ 视频 / 商品 下架 ============

    /** 下架视频：status=2 */
    @Transactional(rollbackFor = Exception.class)
    public void takeDownVideo(Long videoId) {
        UserVideo v = videoMapper.selectById(videoId);
        if (v == null) throw new BizException("视频不存在");
        v.setStatus(2);
        videoMapper.updateById(v);
    }

    /** 上架视频：status=1 */
    @Transactional(rollbackFor = Exception.class)
    public void restoreVideo(Long videoId) {
        UserVideo v = videoMapper.selectById(videoId);
        if (v == null) throw new BizException("视频不存在");
        v.setStatus(1);
        videoMapper.updateById(v);
    }

    /** 全部视频（管理端，含已下架），带用户名 */
    public List<Map<String, Object>> allVideos() {
        List<UserVideo> videos = videoMapper.selectList(new LambdaQueryWrapper<UserVideo>().orderByDesc(UserVideo::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (UserVideo v : videos) {
            Map<String, Object> m = new HashMap<>();
            m.put("video", v);
            User u = userMapper.selectById(v.getUserId());
            m.put("username", u == null ? "未知" : u.getUsername());
            out.add(m);
        }
        return out;
    }

    /** 下架商品：status=2（衣服等） */
    @Transactional(rollbackFor = Exception.class)
    public void takeDownGoods(Long goodsId) {
        Goods g = goodsMapper.selectById(goodsId);
        if (g == null) throw new BizException("商品不存在");
        g.setStatus(2);
        goodsMapper.updateById(g);
    }

    /** 上架商品：status=1 */
    @Transactional(rollbackFor = Exception.class)
    public void restoreGoods(Long goodsId) {
        Goods g = goodsMapper.selectById(goodsId);
        if (g == null) throw new BizException("商品不存在");
        g.setStatus(1);
        goodsMapper.updateById(g);
    }

    // ============ 优惠券发布 ============

    /** 发布优惠券模板（管理端） */
    public CouponTemplate publishCoupon(Map<String, Object> p) {
        String name = str(p, "couponName");
        String code = str(p, "couponCode");
        if (name == null || name.isBlank()) throw new BizException("优惠券名称不能为空");
        if (code == null || code.isBlank()) code = "CP" + System.currentTimeMillis();
        CouponTemplate t = new CouponTemplate();
        t.setCouponCode(code);
        t.setCouponName(name);
        t.setCouponType(intOr(p, "couponType", 1));
        t.setDiscountValue(dec(p, "discountValue"));
        t.setThresholdAmount(decOr(p, "thresholdAmount", BigDecimal.ZERO));
        t.setTotalCount(intOr(p, "totalCount", 100));
        t.setClaimedCount(0);
        t.setUsedCount(0);
        t.setPerUserLimit(intOr(p, "perUserLimit", 1));
        t.setScopeType(intOr(p, "scopeType", 0));
        t.setValidDays(intOr(p, "validDays", 7));
        t.setStatus(intOr(p, "status", 1));
        t.setStartTime(LocalDateTime.now());
        t.setEndTime(plusDays(intOr(p, "durationDays", 30))); // 领取截止时间，表 NOT NULL
        couponMapper.insert(t);
        return t;
    }

    /** 全部优惠券模板（管理端） */
    public List<CouponTemplate> allCoupons() {
        return couponMapper.selectList(new LambdaQueryWrapper<CouponTemplate>().orderByDesc(CouponTemplate::getId));
    }

    // ============ 活动发布 ============

    /** 发布活动 */
    public Activity publishActivity(Map<String, Object> p, Long adminId) {
        String title = str(p, "title");
        if (title == null || title.isBlank()) throw new BizException("活动标题不能为空");
        Activity a = new Activity();
        a.setTitle(title);
        a.setCoverUrl(str(p, "coverUrl"));
        a.setDescription(str(p, "description"));
        a.setDiscountType(intOr(p, "discountType", 1));
        a.setDiscountValue(dec(p, "discountValue"));
        a.setStatus(intOr(p, "status", 1));
        a.setCreatedBy(adminId);
        a.setStartTime(LocalDateTime.now());
        a.setEndTime(plusDays(intOr(p, "durationDays", 30)));
        activityMapper.insert(a);
        return a;
    }

    /** 全部活动（管理端） */
    public List<Activity> allActivities() {
        return activityMapper.selectList(new LambdaQueryWrapper<Activity>().orderByDesc(Activity::getId));
    }

    /** 下架活动 */
    public void takeDownActivity(Long id) {
        Activity a = activityMapper.selectById(id);
        if (a == null) throw new BizException("活动不存在");
        a.setStatus(3);
        activityMapper.updateById(a);
    }

    /** 首页展示：进行中的活动 */
    public List<Activity> activeActivities() {
        return activityMapper.selectList(new LambdaQueryWrapper<Activity>()
                .eq(Activity::getStatus, 1).orderByDesc(Activity::getId));
    }

    // ============ 工具 ============
    private static LocalDateTime plusDays(int days) { return LocalDateTime.now().plusDays(days); }
    private static String str(Map<String, Object> p, String k) { Object v = p.get(k); return v == null ? null : v.toString(); }
    private static Integer intOr(Map<String, Object> p, String k, int d) { Object v = p.get(k); return v == null ? d : (v instanceof Number ? ((Number) v).intValue() : Integer.valueOf(v.toString())); }
    private static BigDecimal dec(Map<String, Object> p, String k) { Object v = p.get(k); return v == null ? null : (v instanceof BigDecimal ? (BigDecimal) v : new BigDecimal(v.toString())); }
    private static BigDecimal decOr(Map<String, Object> p, String k, BigDecimal d) { BigDecimal v = dec(p, k); return v == null ? d : v; }
}
