package com.itxinfei.eldercare.intercept;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ObjectUtil;
import com.itxinfei.eldercare.constant.Constants;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.properties.JwtTokenManagerProperties;
import com.itxinfei.eldercare.utils.JwtUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;

/**
 * 小程序端token校验
 * 统一对请求的合法性进行校验，需要进行2个方面的校验，
 * 一、请求头中是否携带了authorization
 * 二、请求头中是否存在userId，如果不存在则说明是非法请求，响应401状态码
 * 如果是合法请求，将userId存储到ThreadLocal中
 */
@Slf4j
@Component
@EnableConfigurationProperties(JwtTokenManagerProperties.class)
public class UserInterceptor implements HandlerInterceptor {

    @Value("${token.header:authorization}")
    private String header;

    @Autowired
    private JwtTokenManagerProperties jwtTokenManagerProperties;

    @Autowired
    private org.springframework.data.redis.core.StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        //如果不是映射到方法就放行，比如跨域验证请求、静态资源等不需要身份校验的请求
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        //获取header的参数
        String token = request.getHeader(header);

        // 修改点：降级为 debug 且只打印 token 前 8 位，避免完整 JWT 明文进入日志被运维重放冒充用户
        log.debug("开始解析 customer user token {}", token != null && token.length() > 8 ? token.substring(0, 8) + "..." : token);
        if (ObjectUtil.isEmpty(token)) {
            throw new BaseException("小程序登录","401",null,"没有权限,请登录");
        }
        // 兼容 Bearer 前缀
        if (token.startsWith(Constants.TOKEN_PREFIX)) {
            token = token.substring(Constants.TOKEN_PREFIX.length()).trim();
        }
        // 修改点：使用严格解析模式，精确区分"登录已过期"与"凭证无效"（含疑似伪造 token），避免笼统返回未登录
        Map<String, Object> claims = JwtUtil.parseJWTOrThrow(jwtTokenManagerProperties.getBase64EncodedSecretKey(), token);
        if (ObjectUtil.isEmpty(claims)) {
            throw new BaseException("小程序登录","401",null,"没有权限,请登录");
        }

        Long userId = MapUtil.get(claims, Constants.JWT_USERID, Long.class);
        if (ObjectUtil.isEmpty(userId)) {
            throw new BaseException("小程序登录","401",null,"没有权限,请登录");
        }

        // 服务端在线状态校验：除 JWT 验签外，当前 token 还须命中 Redis 白名单且与登录时写入的一致。
        // 这样仅凭签名密钥伪造的 token、已登出或被新登录挤掉的旧 token 都会被拒绝，token 也因此可被服务端吊销。
        String onlineToken = stringRedisTemplate.opsForValue()
                .get(Constants.CUSTOMER_USER_TOKEN_PREFIX + userId);
        if (ObjectUtil.isEmpty(onlineToken) || !onlineToken.equals(token)) {
            log.warn("C端 token 未命中在线白名单，可能已登出或在其他设备登录, userId={}", userId);
            throw new BaseException("小程序登录","401",null,"登录状态已失效,请重新登录");
        }

        UserThreadLocal.set(userId);

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        //修改点：统一清理全部线程局部变量（subject 与 user），与 ThreadLocalClearFilter 双保险，防止串号/越权
        UserThreadLocal.clearAll();
    }
}
