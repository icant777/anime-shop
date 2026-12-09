package com.anime.backend.service;

import com.anime.backend.common.BizException;
import com.anime.backend.entity.User;
import com.anime.backend.mapper.UserMapper;
import com.anime.backend.util.Md5Util;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 用户服务：注册、登录、会话校验
 * 会话方案：登录成功生成 token，Redis 里存 token -> userId，设 2 小时过期。
 * 前端每次请求带请求头 token，后端靠它认人。
 */
@Service//Spring boot=一个对象工厂（容器），程序启动时把带注解的类都new好存起来，谁要用就自动递给谁，这叫依赖注入
@RequiredArgsConstructor//容器启动时，看到这些标签就把类new出来，放进一个大盒子（ioc容器），这些对象统称为bean
public class UserService {

    private final UserMapper userMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SmsCodeService smsCodeService;//类上面还有个 @RequiredArgsConstructor（第 21 行）。//这套组合的意思是： “这三个 final 字段，容器你 new 我的时候自动帮我填进去”，——Lombok 的 @RequiredArgsConstructor 自动生成一个构造器，Spring 把盒子里的 userMapper、redisTemplate、smsCodeService 按类型找出来，传进构造器

    private static final String TOKEN_PREFIX = "anime:token:";
    private static final long TOKEN_TTL_HOURS = 2;

    /** 老接口：前端现有的「用户名+密码」注册，不带验证码 */
    public Map<String, Object> register(String username, String password, String phone) {
        return register(username, password, phone, null);
    }

    /**
     * 注册：传了 code 就先校验手机验证码。
     * 手机号验证码注册允许不填用户名/密码——用户名自动生成、密码随机，
     * 之后用「手机号+验证码」登录即可。
     */
    public Map<String, Object> register(String username, String password, String phone, String code) {
        boolean byCode = code != null && !code.isBlank();

        if (username == null || username.isBlank()) {
            if (phone == null || phone.isBlank()) {
                throw new BizException("用户名或手机号不能为空");
            }
            username = "user_" + phone; // 只给手机号也能注册
        }
        if (!byCode && (password == null || password.isBlank())) {
            throw new BizException("密码不能为空");
        }

        Long exist = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (exist != null && exist > 0) {
            throw new BizException("用户名已存在");
        }
        if (phone != null && !phone.isBlank()) {
            Long phoneUsed = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
            if (phoneUsed != null && phoneUsed > 0) {
                throw new BizException("手机号已注册");
            }
        }

        // 前置检查都过了再消费验证码，避免注册失败白费一个验证码
        if (byCode) {
            smsCodeService.verifyCode(phone, code);
        }

        User user = new User();
        user.setUsername(username);
        // 验证码注册的初始密码是随机的，用户不知道也没关系：登录走验证码
        user.setPasswordHash(Md5Util.md5(password == null || password.isBlank()
                ? UUID.randomUUID().toString() : password));
        user.setPhone(phone);
        user.setStatus(1);
        user.setRealnameStatus(0);
        userMapper.insert(user);

        Map<String, Object> result = new HashMap<>();
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        return result;
    }

    /** 老接口：用户名 + 密码登录（前端现有流程不变） */
    public Map<String, Object> login(String username, String password) {
        if (username == null || password == null) {
            throw new BizException("用户名或密码错误");
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));//User::getUsername，告诉mybatis拿username这个属性去对表的username列，这个用Java属性指代数据库列就是mybatis-plus最核心的写法叫lambda条件
        if (user == null || !Md5Util.md5(password).equals(user.getPasswordHash())) {//对比密码
            throw new BizException("用户名或密码错误");
        }
        return issueToken(user);
    }

    /** 新接口：手机号 + 验证码登录（免密码），验证码错 5 次锁 2 分钟 */
    public Map<String, Object> loginByPhone(String phone, String code) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
        if (user == null) {
            throw new BizException("该手机号尚未注册，请先注册");
        }
        smsCodeService.verifyCode(phone, code); // 先确认人存在，再消费验证码
        return issueToken(user);
    }

    /** 登录成功统一发 token：写 Redis，返回前端 */
    private Map<String, Object> issueToken(User user) {
        if (user.getStatus() != null && user.getStatus() != 1) {
            throw new BizException("账号已被冻结或注销");
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(TOKEN_PREFIX + token, user.getId(), TOKEN_TTL_HOURS, TimeUnit.HOURS);

        user.setPasswordHash(null); // 不把密码散列返回前端
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", user);
        return result;
    }

    /** 按 token 取当前用户；返回 null 表示未登录 */
    public User currentUser(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Object uid = redisTemplate.opsForValue().get(TOKEN_PREFIX + token);
        if (uid == null) {
            return null;
        }
        User user = userMapper.selectById(((Number) uid).longValue());
        if (user != null) {
            user.setPasswordHash(null);
        }
        return user;
    }

    /** 退出：删 Redis token */
    public void logout(String token) {
        if (token != null) {
            redisTemplate.delete(TOKEN_PREFIX + token);
        }
    }

    /** 内部用：按 id 取用户（不脱敏），其他 Service 调 */
    public User getById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        return user;
    }
}
