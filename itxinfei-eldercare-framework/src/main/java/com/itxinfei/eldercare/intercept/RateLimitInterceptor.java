package com.itxinfei.eldercare.intercept;

import com.itxinfei.eldercare.exception.BaseException;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.concurrent.TimeUnit;

/**
 * 接口限流拦截器（Redisson 分布式限流）。
 * <p>
 * 修改点：新增——对指定接口路径按「IP + URI」维度做分布式限流，
 * 防止登录接口被暴力破解、公共接口被刷量（图床滥用等）。
 * 通过配置开关控制是否启用，默认关闭不影响现有接口行为。
 */
@Slf4j
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    @Autowired
    private RedissonClient redissonClient;

    /**
     * 是否启用限流（默认关闭，通过配置 itxinfei-eldercare.framework.rate-limit.enabled 开启）
     */
    @Value("${itxinfei-eldercare.framework.rate-limit.enabled:false}")
    private boolean rateLimitEnabled;

    /**
     * 限流速率：每 rateLimitInterval 秒允许 rateLimitRate 次
     */
    @Value("${itxinfei-eldercare.framework.rate-limit.rate:10}")
    private int rateLimitRate;

    /**
     * 限流窗口（秒）
     */
    @Value("${itxinfei-eldercare.framework.rate-limit.interval:1}")
    private int rateLimitInterval;

    /**
     * 限流 key 前缀
     */
    private static final String RATE_LIMIT_PREFIX = "rate-limit:";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!rateLimitEnabled) {
            return true;
        }
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        String ip = getClientIp(request);
        String uri = request.getRequestURI();
        String key = RATE_LIMIT_PREFIX + ip + ":" + uri;
        RRateLimiter rateLimiter = redissonClient.getRateLimiter(key);
        // 初始化限流器（幂等：已初始化则跳过）
        rateLimiter.trySetRate(RateType.OVERALL, rateLimitRate, rateLimitInterval, RateIntervalUnit.SECONDS);
        // 说明：RRateLimiter（Redisson 3.11.2）不直接暴露 expire(long, TimeUnit)，
        // 限流 key 数量上限为「IP × URI」组合，量级有限；长期不活跃 key 由 Redis 内存策略兜底，
        // 如需主动清理可在调用侧定期删除 rate-limit:* 前缀键。
        if (!rateLimiter.tryAcquire(1)) {
            log.warn("接口触发限流, ip={}, uri={}", ip, uri);
            throw new BaseException("请求过于频繁，请稍后再试");
        }
        return true;
    }

    /**
     * 获取客户端真实 IP（兼容反向代理 X-Forwarded-For）。
     *
     * @param request 请求
     * @return 客户端 IP
     */
    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isEmpty()) {
            // 取最左（真实客户端）IP
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
