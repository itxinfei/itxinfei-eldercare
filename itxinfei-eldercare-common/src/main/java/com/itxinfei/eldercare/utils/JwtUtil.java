package com.itxinfei.eldercare.utils;

import com.alibaba.fastjson.JSON;
import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTCreator;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.exceptions.TokenExpiredException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.itxinfei.eldercare.exception.BaseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * JWT 工具类（java-jwt 4.4.0，手册 §2.1 itxinfei-eldercare 定版；替代原 jjwt 0.11.5）。
 *
 * <p>与原 jjwt 实现保持行为一致：HS256、固定密钥、ttl 毫秒、parseJWT 校验失败返回 null、
 * parseJWTOrThrow 抛 BaseException。密钥同为 UTF-8 原始字节派生 HMAC-SHA256，
 * 历史已签发的 token 可继续验证，迁移平滑。</p>
 *
 * <p>对外 claims 类型由 {@code io.jsonwebtoken.Claims} 改为 {@code Map<String, Object>}：
 * 直接解析 payload JSON 反序列化（fastjson），数字/布尔/对象类型语义与 jjwt 的 Jackson
 * 反序列化基本一致（小整数 Integer、大整数 Long、字符串 String）。</p>
 */
public class JwtUtil {
    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    /**
     * 生成jwt
     * 使用Hs256算法, 私匙使用固定秘钥
     *
     * @param secretKey jwt秘钥
     * @param ttlMillis jwt过期时间（毫秒）
     * @param claims    设置的信息
     * @return token
     */
    public static String createJWT(String secretKey, long ttlMillis, Map<String, Object> claims) {
        JWTCreator.Builder builder = JWT.create()
                .withExpiresAt(new Date(System.currentTimeMillis() + ttlMillis));
        if (claims != null) {
            claims.forEach((name, value) -> putClaim(builder, name, value));
        }
        return builder.sign(Algorithm.HMAC256(secretKey));
    }

    /**
     * 将单个 claim 按类型写入 builder；复杂对象兜底序列化为 JSON 字符串，读取方自行反序列化。
     */
    private static void putClaim(JWTCreator.Builder builder, String name, Object value) {
        if (value == null) {
            builder.withClaim(name, (String) null);
        } else if (value instanceof String) {
            builder.withClaim(name, (String) value);
        } else if (value instanceof Integer) {
            builder.withClaim(name, (Integer) value);
        } else if (value instanceof Long) {
            builder.withClaim(name, (Long) value);
        } else if (value instanceof Double) {
            builder.withClaim(name, (Double) value);
        } else if (value instanceof Boolean) {
            builder.withClaim(name, (Boolean) value);
        } else if (value instanceof Date) {
            builder.withClaim(name, (Date) value);
        } else if (value instanceof List) {
            builder.withClaim(name, (List<?>) value);
        } else {
            builder.withClaim(name, JSON.toJSONString(value));
        }
    }

    /**
     * Token解密
     *
     * @param secretKey jwt秘钥 此秘钥一定要保留好在服务端, 不能暴露出去, 否则sign就可以被伪造, 如果对接多个客户端建议改造成多个
     * @param token     加密后的token
     * @return claims，校验失败返回 null（不抛异常，由调用方决定 401/拒绝）；
     *         修改点：区分异常类型并记录日志，避免签名被篡改等安全事件被静默吞掉
     */
    public static Map<String, Object> parseJWT(String secretKey, String token) {
        try {
            return parsePayload(verify(token, secretKey));
        } catch (TokenExpiredException e) {
            // 正常过期，仅记录调试信息，返回 null 由调用方按未登录处理
            log.debug("JWT 已过期: {}", e.getMessage());
            return null;
        } catch (JWTVerificationException e) {
            // 签名错误/格式非法/不支持，可能是伪造 token 攻击，记录安全告警
            log.warn("JWT 校验失败（疑似伪造或被篡改）: {}", e.getMessage());
            return null;
        } catch (Exception e) {
            log.warn("JWT 解析异常: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 修改点：Token解密（严格模式），校验失败直接抛出业务异常，便于调用方精确区分
     * "未登录/已过期" 与 "凭证无效"，不再以 null 笼统处理。
     *
     * @param secretKey jwt秘钥
     * @param token     加密后的token
     * @return 解析出的 claims
     * @throws BaseException 过期或凭证无效时抛出
     */
    public static Map<String, Object> parseJWTOrThrow(String secretKey, String token) {
        try {
            return parsePayload(verify(token, secretKey));
        } catch (TokenExpiredException e) {
            throw new BaseException("登录已过期，请重新登录");
        } catch (JWTVerificationException e) {
            log.warn("JWT 校验失败（疑似伪造或被篡改）: {}", e.getMessage());
            throw new BaseException("登录凭证无效");
        } catch (Exception e) {
            log.warn("JWT 解析异常: {}", e.getMessage());
            throw new BaseException("登录凭证无效");
        }
    }

    /**
     * 验签（HS256）；失败抛 TokenExpiredException / JWTVerificationException。
     */
    private static DecodedJWT verify(String token, String secretKey) {
        return JWT.require(Algorithm.HMAC256(secretKey)).build().verify(token);
    }

    /**
     * 直接解析 payload JSON 为 Map，避免逐个 Claim 猜类型，语义等价于原 jjwt Claims。
     */
    private static Map<String, Object> parsePayload(DecodedJWT jwt) {
        String payload = new String(Base64.getUrlDecoder().decode(jwt.getPayload()), StandardCharsets.UTF_8);
        return JSON.parseObject(payload);
    }

}
