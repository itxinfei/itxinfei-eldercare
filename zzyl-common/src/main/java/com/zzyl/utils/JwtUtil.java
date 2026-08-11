package com.zzyl.utils;

import com.zzyl.exception.BaseException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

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
        // 设置jwt的body（jjwt 0.11.x：signWith 需 Key 对象，HS256 由 hmacShaKeyFor 派生）
        JwtBuilder builder = Jwts.builder()
                .setClaims(claims)
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8)))
                .setExpiration(new Date(System.currentTimeMillis() + ttlMillis));

        return builder.compact();
    }

    /**
     * Token解密
     *
     * @param secretKey jwt秘钥 此秘钥一定要保留好在服务端, 不能暴露出去, 否则sign就可以被伪造, 如果对接多个客户端建议改造成多个
     * @param token     加密后的token
     * @return claims，校验失败返回 null（不抛异常，由调用方决定 401/拒绝）；
     *         修改点：区分异常类型并记录日志，避免签名被篡改等安全事件被静默吞掉
     */
    public static Claims parseJWT(String secretKey, String token) {
        try {
            // 得到DefaultJwtParser（jjwt 0.11.x：parser() 已废弃，改用 parserBuilder()）
            return Jwts.parserBuilder()
                    .setSigningKey(secretKey.getBytes(StandardCharsets.UTF_8))
                    .build()
                    .parseClaimsJws(token).getBody();
        } catch (ExpiredJwtException e) {
            // 正常过期，仅记录调试信息，返回 null 由调用方按未登录处理
            log.debug("JWT 已过期: {}", e.getMessage());
            return null;
        } catch (SignatureException | MalformedJwtException | UnsupportedJwtException e) {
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
    public static Claims parseJWTOrThrow(String secretKey, String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(secretKey.getBytes(StandardCharsets.UTF_8))
                    .build()
                    .parseClaimsJws(token).getBody();
        } catch (ExpiredJwtException e) {
            throw new BaseException("登录已过期，请重新登录");
        } catch (SignatureException | MalformedJwtException | UnsupportedJwtException e) {
            log.warn("JWT 校验失败（疑似伪造或被篡改）: {}", e.getMessage());
            throw new BaseException("登录凭证无效");
        } catch (Exception e) {
            log.warn("JWT 解析异常: {}", e.getMessage());
            throw new BaseException("登录凭证无效");
        }
    }

}
