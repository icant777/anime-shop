package com.anime.backend.service;

import com.anime.backend.common.BizException;
import com.anime.backend.entity.*;
import com.anime.backend.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 商家端：我的店铺商品、上架/下架、新增售卖类目。
 * 商家账号 user.role=2，通过 merchant.owner_user_id 关联到 merchant.id。
 */
@Service
@RequiredArgsConstructor
public class MerchantService {

    private final UserMapper userMapper;
    private final MerchantMapper merchantMapper;
    private final GoodsMapper goodsMapper;
    private final GoodsCategoryMapper categoryMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 买家申请成为卖家（完整版自助开通）：
     * 1) 只允许正常状态的买家(role=1)申请；2) 建一条 merchant 店铺并绑定当前用户；
     * 3) 把 user.role 改成 2；4) 清掉 Redis 里的旧角色缓存，否则前端还是买家。
     * 全程一个事务：任何一步失败都回滚，不会出现"角色变了但没店铺"的脏数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public Merchant apply(Long userId, String shopName) {
        User u = userMapper.selectById(userId);
        if (u == null) throw new BizException("用户不存在");
        if (u.getStatus() != null && u.getStatus() != 1) throw new BizException("账号状态异常，无法申请");
        Integer role = u.getRole() == null ? 1 : u.getRole();
        if (role != 1) throw new BizException(role == 2 ? "你已经是商家了" : "管理员账号无需申请商家");

        Long bound = merchantMapper.selectCount(new LambdaQueryWrapper<Merchant>().eq(Merchant::getOwnerUserId, userId));
        if (bound != null && bound > 0) throw new BizException("该账号已绑定店铺，请勿重复申请");

        String name = (shopName == null || shopName.isBlank()) ? (u.getUsername() + "的小店") : shopName.trim();
        Merchant m = new Merchant();
        m.setShopName(name);
        m.setOwnerUserId(userId);
        m.setStatus(1);
        merchantMapper.insert(m);

        u.setRole(2);
        userMapper.updateById(u);

        // 角色缓存在 Redis 里存了 2 小时，不清的话接口仍按买家(1)判定，会 403
        redisTemplate.delete("anime:role:" + userId);
        return m;
    }

    /** 当前登录用户绑定的商家；没有则抛错 */
    public Merchant myShop(Long userId) {
        Merchant m = merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>().eq(Merchant::getOwnerUserId, userId));
        if (m == null) throw new BizException("当前账号未绑定商家店铺");
        return m;
    }

    /** 店铺信息 + 在售商品 */
    public Map<String, Object> myHome(Long userId) {
        Merchant m = myShop(userId);
        List<Goods> goods = goodsMapper.selectList(new LambdaQueryWrapper<Goods>()
                .eq(Goods::getMerchantId, m.getId())
                .eq(Goods::getDeleted, 0)
                .orderByDesc(Goods::getId));
        Map<String, Object> out = new HashMap<>();
        out.put("shop", m);
        out.put("goods", goods);
        out.put("goodsCount", goods.size());
        return out;
    }

    /** 商家上架商品：走和 AdminService.addGoods 相同的必填校验，但强制归属自己的店铺 */
    @Transactional(rollbackFor = Exception.class)
    public Goods addMyGoods(Long userId, Map<String, Object> p) {
        Merchant m = myShop(userId);
        String code = str(p, "goodsCode");
        String name = str(p, "goodsName");
        Long ipId = lng(p, "ipId");
        Long characterId = lng(p, "characterId");
        if (code == null || name == null || ipId == null || characterId == null) {
            throw new BizException("必填：goodsCode、goodsName、ipId、characterId");
        }
        Long dup = goodsMapper.selectCount(new LambdaQueryWrapper<Goods>().eq(Goods::getGoodsCode, code));
        if (dup != null && dup > 0) throw new BizException("商品编码已存在：" + code);
        Goods g = new Goods();
        g.setGoodsCode(code);
        g.setGoodsName(name);
        g.setIpId(ipId);
        g.setCharacterId(characterId);
        g.setMerchantId(m.getId());
        g.setCategory(str(p, "category"));
        g.setCategoryId(lng(p, "categoryId"));
        g.setSaleMode(intOr(p, "saleMode", 1));
        g.setMinPrice(dec(p, "minPrice"));
        g.setDeposit(decOr(p, "deposit", java.math.BigDecimal.ZERO));
        g.setImages(str(p, "images"));
        g.setAttributes(str(p, "attributes"));
        g.setDetail(str(p, "detail"));
        g.setStatus(intOr(p, "status", 1));
        g.setAuditStatus(1);
        g.setPushStatus(0);
        g.setDeleted(0);
        goodsMapper.insert(g);
        return g;
    }

    /** 商家改自己商品上下架状态（只能改自己的，防越权） */
    @Transactional(rollbackFor = Exception.class)
    public void toggleMyGoods(Long userId, Long goodsId, Integer status) {
        Merchant m = myShop(userId);
        Goods g = goodsMapper.selectById(goodsId);
        if (g == null) throw new BizException("商品不存在");
        if (!m.getId().equals(g.getMerchantId())) throw new BizException("只能操作自己店铺的商品");
        g.setStatus(status == null ? (g.getStatus() == 1 ? 2 : 1) : status);
        goodsMapper.updateById(g);
    }

    /** 商家新增售卖类目（二级分类，parentId 指定所属一级） */
    public GoodsCategory addCategory(Long userId, Map<String, Object> p) {
        myShop(userId); // 校验商家身份
        String name = str(p, "categoryName");
        if (name == null || name.isBlank()) throw new BizException("分类名不能为空");
        Long parentId = lng(p, "parentId");
        GoodsCategory c = new GoodsCategory();
        c.setCategoryName(name);
        String code = str(p, "categoryCode");
        if (code == null || code.isBlank()) code = "CAT" + System.currentTimeMillis();
        c.setCategoryCode(code);
        c.setParentId(parentId);
        c.setLevel(parentId == null ? 1 : 2);
        c.setSortNo(intOr(p, "sortNo", 0));
        c.setIconUrl(str(p, "iconUrl"));
        c.setDescription(str(p, "description"));
        c.setStatus(1);
        categoryMapper.insert(c);
        return c;
    }

    /** 全部类目（新增类目时选父级用） */
    public List<GoodsCategory> categories() {
        return categoryMapper.selectList(new LambdaQueryWrapper<GoodsCategory>()
                .eq(GoodsCategory::getStatus, 1).orderByAsc(GoodsCategory::getLevel).orderByAsc(GoodsCategory::getSortNo));
    }

    private static String str(Map<String, Object> p, String k) { Object v = p.get(k); return v == null ? null : v.toString(); }
    private static Long lng(Map<String, Object> p, String k) { Object v = p.get(k); if (v == null) return null; return v instanceof Number ? ((Number) v).longValue() : Long.valueOf(v.toString()); }
    private static Integer intOr(Map<String, Object> p, String k, int d) { Object v = p.get(k); return v == null ? d : (v instanceof Number ? ((Number) v).intValue() : Integer.valueOf(v.toString())); }
    private static java.math.BigDecimal dec(Map<String, Object> p, String k) { Object v = p.get(k); return v == null ? null : (v instanceof java.math.BigDecimal ? (java.math.BigDecimal) v : new java.math.BigDecimal(v.toString())); }
    private static java.math.BigDecimal decOr(Map<String, Object> p, String k, java.math.BigDecimal d) { java.math.BigDecimal v = dec(p, k); return v == null ? d : v; }
}
