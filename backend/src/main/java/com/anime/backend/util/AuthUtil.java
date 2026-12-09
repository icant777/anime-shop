package com.anime.backend.util;

import com.anime.backend.common.BizException;
import com.anime.backend.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 鉴权工具：从请求头 token 读当前登录用户 id。
 * 和 UserService 用同一个 Redis key 前缀（anime:token:）。
 */
@Component
@RequiredArgsConstructor
public class AuthUtil {

    public static final String TOKEN_PREFIX = "anime:token:";
    private final RedisTemplate<String, Object> redisTemplate;

    private String token() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return null;
        }
        HttpServletRequest req = attrs.getRequest();
        String token = req.getHeader("token");
        if (token == null || token.isBlank()) {
            token = req.getParameter("token"); // 也允许 URL 参数，方便调试
        }
        return token;
    }

    /** 未登录返回 null */
    public Long currentUserIdOrNull() {
        String token = token();
        if (token == null || token.isBlank()) {
            return null;
        }
        Object uid = redisTemplate.opsForValue().get(TOKEN_PREFIX + token);
        return uid == null ? null : ((Number) uid).longValue();
    }

    /** 未登录直接抛 401 */
    public Long requireUserId() {
        Long uid = currentUserIdOrNull();
        if (uid == null) {
            throw new BizException(401, "未登录或登录已过期");
        }
        return uid;
    }

    /**
     * 要求管理员身份（role=3），否则抛 403。
     * 教学项目：读 user 表的 role 字段判断，真实项目应放 Spring Security。
     */
    public Long requireAdminId() {
        Long uid = requireUserId();
        Object role = redisTemplate.opsForValue().get("anime:role:" + uid);
        Integer r;
        if (role instanceof Number) {
            r = ((Number) role).intValue();
        } else {
            r = userMapper.selectById(uid).getRole();
            redisTemplate.opsForValue().set("anime:role:" + uid, r, 2, java.util.concurrent.TimeUnit.HOURS);
        }
        if (r == null || r != 3) {
            throw new BizException(403, "需要管理员权限");
        }
        return uid;
    }

    /** 取当前用户角色：1买家 2商家 3管理员 */
    public Integer currentRole() {
        Long uid = currentUserIdOrNull();
        if (uid == null) return null;
        Object role = redisTemplate.opsForValue().get("anime:role:" + uid);
        if (role instanceof Number) return ((Number) role).intValue();
        User u = userMapper.selectById(uid);
        Integer r = u == null ? null : u.getRole();
        if (r != null) redisTemplate.opsForValue().set("anime:role:" + uid, r, 2, java.util.concurrent.TimeUnit.HOURS);
        return r;
    }

    private final com.anime.backend.mapper.UserMapper userMapper;
}
