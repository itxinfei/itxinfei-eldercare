package com.zzyl.utils;

import com.zzyl.exception.BaseException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.SignatureException;
import io.jsonwebtoken.UnsupportedJwtException;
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
        // 指定签名的时候使用的签名算法，也就是header那部分
        SignatureAlgorithm signatureAlgorithm = SignatureAlgorithm.HS256;

        // 设置jwt的body
        JwtBuilder builder = Jwts.builder()
                // 如果有私有声明，一定要先设置这个自己创建的私有的声明，这个是给builder的claim赋值，一旦写在标准的声明赋值之后，就是覆盖了那些标准的声明的
                .setClaims(claims)
                // 设置签名使用的签名算法和签名使用的秘钥
                .signWith(signatureAlgorithm, secretKey.getBytes(StandardCharsets.UTF_8))
                // 设置过期时间（毫秒）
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
            // 得到DefaultJwtParser
            return Jwts.parser()
                    // 设置签名的秘钥
                    .setSigningKey(secretKey.getBytes(StandardCharsets.UTF_8))
                    // 设置需要解析的jwt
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
            return Jwts.parser()
                    .setSigningKey(secretKey.getBytes(StandardCharsets.UTF_8))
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
