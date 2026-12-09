package com.anime.backend.service;

import com.anime.backend.common.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;

/**
 * 模拟短信验证码服务
 *
 * 真实项目里验证码由短信平台（阿里云/腾讯云短信）发给用户手机，
 * 课程项目没有短信通道，所以这里把验证码直接打印在后端控制台，
 * 相当于"短信发到了控制台"，学生从控制台抄验证码填到前端即可。
 *
 * 三个 Redis key（都以手机号为后缀，即"同一账号"维度）：
 *   anime:sms:code:{phone}  -> 当前有效验证码，5 分钟过期
 *   anime:sms:fail:{phone}  -> 连续输错次数，5 分钟过期
 *   anime:sms:lock:{phone}  -> 锁定标记，2 分钟过期；存在即禁止一切验证
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsCodeService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String CODE_PREFIX = "anime:sms:code:";
    private static final String FAIL_PREFIX = "anime:sms:fail:";
    private static final String LOCK_PREFIX = "anime:sms:lock:";

    private static final int CODE_TTL_MINUTES = 5;   // 验证码有效期
    private static final int MAX_FAIL = 5;           // 最多错 5 次
    private static final int LOCK_MINUTES = 2;       // 锁定 2 分钟

    private final SecureRandom random = new SecureRandom();

    /** 发送验证码：生成 6 位随机数 -> 打印控制台 -> 存 Redis */
    public void sendCode(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new BizException("手机号不能为空");
        }
        //  lock 还在就别想靠"重新发送"绕过锁定
        if (redisTemplate.hasKey(LOCK_PREFIX + phone)) {
            throw new BizException("账号已锁定，请 " + LOCK_MINUTES + " 分钟后再试");
        }

        // 补零到 6 位：123 -> 000123，保证长度固定
        String code = String.format("%06d", random.nextInt(1_000_000));

        redisTemplate.opsForValue().set(CODE_PREFIX + phone, code, CODE_TTL_MINUTES, TimeUnit.MINUTES);
        redisTemplate.delete(FAIL_PREFIX + phone); // 重新发送 = 错误次数清零

        // 这就是"模拟短信"：不调短信 API，直接打到控制台
        log.info("\n\n========== 模拟短信验证码 ==========\n手机号：{}\n验证码：{}\n有效期：{} 分钟\n===================================\n",
                phone, code, CODE_TTL_MINUTES);
    }

    /**
     * 校验验证码。顺序很重要：
     * 先查锁 -> 再查验证码是否过期 -> 再比对 -> 错了累加次数 -> 到 5 次上锁
     */
    public void verifyCode(String phone, String code) {
        if (phone == null || phone.isBlank()) {
            throw new BizException("手机号不能为空");
        }
        if (code == null || code.isBlank()) {
            throw new BizException("请输入验证码");
        }

        // ① 锁定期内一律拒绝，哪怕验证码输对了也不放行
        Object lockAt = redisTemplate.opsForValue().get(LOCK_PREFIX + phone);
        if (lockAt != null) {
            long left = LOCK_MINUTES * 60L - (System.currentTimeMillis() - ((Number) lockAt).longValue()) / 1000;
            throw new BizException("验证码错误次数过多，账号已锁定，请 " + Math.max(1, left) + " 秒后再试");
        }

        // ② 没发过 / 已过期
        Object realCode = redisTemplate.opsForValue().get(CODE_PREFIX + phone);
        if (realCode == null) {
            throw new BizException("验证码已过期，请重新发送");
        }

        // ③ 比对
        if (!code.equals(realCode.toString())) {
            int fail = increaseFail(phone);
            if (fail >= MAX_FAIL) {
                lock(phone);
                throw new BizException("验证码连续输错 " + MAX_FAIL + " 次，账号已锁定 " + LOCK_MINUTES + " 分钟");
            }
            throw new BizException("验证码错误，还可尝试 " + (MAX_FAIL - fail) + " 次");
        }

        // ④ 验证成功：立即删掉验证码和错误次数（一次性，防止同一个码反复用）
        redisTemplate.delete(CODE_PREFIX + phone);
        redisTemplate.delete(FAIL_PREFIX + phone);
    }

    /** 错误次数 +1，并跟着验证码一起 5 分钟后自动清零 */
    private int increaseFail(String phone) {
        String key = FAIL_PREFIX + phone;
        Object old = redisTemplate.opsForValue().get(key);
        int n = (old == null ? 0 : ((Number) old).intValue()) + 1;
        redisTemplate.opsForValue().set(key, n, CODE_TTL_MINUTES, TimeUnit.MINUTES);
        return n;
    }

    /** 上锁：写锁定标记（2 分钟 TTL），同时把验证码和计数清掉 */
    private void lock(String phone) {
        redisTemplate.opsForValue().set(LOCK_PREFIX + phone, System.currentTimeMillis(), LOCK_MINUTES, TimeUnit.MINUTES);
        redisTemplate.delete(CODE_PREFIX + phone);
        redisTemplate.delete(FAIL_PREFIX + phone);
    }
}
