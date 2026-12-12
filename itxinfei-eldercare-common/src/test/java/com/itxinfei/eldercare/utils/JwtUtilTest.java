package com.itxinfei.eldercare.utils;

import com.itxinfei.eldercare.exception.BaseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link JwtUtil} JWT 工具单元测试（安全关键路径：登录认证）。
 *
 * <p>固化行为：
 * <ol>
 *   <li>createJWT → parseJWT round-trip 可还原 claims；</li>
 *   <li>密钥错误的 token 解析返回 null（parseJWT）或抛 BaseException（parseJWTOrThrow）；</li>
 *   <li>被篡改的 token 解析返回 null / 抛异常；</li>
 *   <li>过期 token 解析返回 null / 抛“登录已过期”。</li>
 * </ol>
 *
 * @author itxinfei-eldercare
 */
@DisplayName("JwtUtil 认证工具")
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-which-is-long-enough-for-hs256-123456";
    private static final String WRONG_SECRET = "another-secret-key-which-is-also-long-enough-123456";

    @Test
    @DisplayName("createJWT 生成的 token 可被 parseJWT 还原 claims")
    void roundTrip_parseJwt() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", 1001L);
        claims.put("username", "zhangsan");

        String token = JwtUtil.createJWT(SECRET, 30 * 60 * 1000L, claims);
        Map<String, Object> parsed = JwtUtil.parseJWT(SECRET, token);

        assertNotNull(parsed);
        assertEquals(1001, parsed.get("userId"));
        assertEquals("zhangsan", parsed.get("username"));
    }

    @Test
    @DisplayName("密钥错误的 token：parseJWT 返回 null")
    void wrongSecret_parseJwtReturnsNull() {
        String token = JwtUtil.createJWT(SECRET, 30 * 60 * 1000L, new HashMap<>());
        assertNull(JwtUtil.parseJWT(WRONG_SECRET, token), "错误密钥不应解析出 claims");
    }

    @Test
    @DisplayName("被篡改的 token：parseJWT 返回 null")
    void tamperedToken_parseJwtReturnsNull() {
        String token = JwtUtil.createJWT(SECRET, 30 * 60 * 1000L, new HashMap<>());
        String tampered = token.substring(0, token.length() - 3) + "abc";
        assertNull(JwtUtil.parseJWT(SECRET, tampered));
    }

    @Test
    @DisplayName("过期 token：parseJWT 返回 null（不抛异常）")
    void expiredToken_parseJwtReturnsNull() {
        String token = JwtUtil.createJWT(SECRET, -1000L, new HashMap<>());
        assertNull(JwtUtil.parseJWT(SECRET, token), "过期 token 应返回 null 由调用方判未登录");
    }

    @Test
    @DisplayName("密钥错误的 token：parseJWTOrThrow 抛 BaseException")
    void wrongSecret_parseJwtOrThrowThrows() {
        String token = JwtUtil.createJWT(SECRET, 30 * 60 * 1000L, new HashMap<>());
        assertThrows(BaseException.class, () -> JwtUtil.parseJWTOrThrow(WRONG_SECRET, token));
    }

    @Test
    @DisplayName("过期 token：parseJWTOrThrow 抛 BaseException（登录已过期）")
    void expiredToken_parseJwtOrThrowThrows() {
        String token = JwtUtil.createJWT(SECRET, -1000L, new HashMap<>());
        assertThrows(BaseException.class, () -> JwtUtil.parseJWTOrThrow(SECRET, token));
    }
}
