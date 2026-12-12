package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.BoundValueOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CodeUtil} 编码生成逻辑的单元测试。
 *
 * <p>generateCode / generateCode2 依赖 Redis 自增保证唯一性，使用 Mockito mock RedisTemplate，
 * 固化「前缀 + yyyyMMddHHmmss + 自增序号」的编码格式，以及 expire=0 时默认兜底为 5 秒的行为。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("CodeUtil 编码生成")
@ExtendWith(MockitoExtension.class)
class CodeUtilTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private BoundValueOperations<String, String> boundValueOperations;

    @Test
    @DisplayName("generateCode：编码格式为 前缀+yyyyMMddHHmmss+自增序号")
    void generateCode_format() {
        String prefix = "TZ";
        when(redisTemplate.boundValueOps(anyString())).thenReturn(boundValueOperations);
        when(boundValueOperations.increment()).thenReturn(1L);

        String code = CodeUtil.generateCode(prefix, redisTemplate, 10);

        assertNotNull(code);
        assertTrue(code.startsWith(prefix), "编码应以前缀开头");
        // 前缀(2) + 时间(14) + 序号(>=1)
        assertTrue(code.length() >= prefix.length() + 14, "编码应包含时间戳与序号");
        String tail = code.substring(prefix.length());
        // 前 14 位为时间戳数字，剩余为自增序号
        assertTrue(tail.matches("\\d{14,}\\d+"), "时间戳+序号应为纯数字: " + tail);
    }

    @Test
    @DisplayName("generateCode：expire=0 时默认兜底为 5 秒过期")
    void generateCode_defaultExpireWhenZero() {
        when(redisTemplate.boundValueOps(anyString())).thenReturn(boundValueOperations);
        when(boundValueOperations.increment()).thenReturn(3L);

        CodeUtil.generateCode("HT", redisTemplate, 0);

        verify(redisTemplate, times(1)).expire(anyString(), eq(5L), eq(TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("generateCode2：编码格式正确且序号非负")
    void generateCode2_format() {
        when(redisTemplate.boundValueOps(anyString())).thenReturn(boundValueOperations);
        when(boundValueOperations.increment()).thenReturn(7L);

        String code = CodeUtil.generateCode2("HT", redisTemplate, 30);

        assertNotNull(code);
        assertTrue(code.startsWith("HT"));
        assertTrue(code.matches("HT\\d{14,}\\d+"), "编码格式异常: " + code);
    }

    @Test
    @DisplayName("generateCode2：expireSeconds<=0 时默认兜底为 5 秒")
    void generateCode2_defaultExpire() {
        when(redisTemplate.boundValueOps(anyString())).thenReturn(boundValueOperations);
        when(boundValueOperations.increment()).thenReturn(1L);

        CodeUtil.generateCode2("TZ", redisTemplate, -1);

        verify(redisTemplate, times(1)).expire(anyString(), eq(5L), eq(TimeUnit.SECONDS));
    }
}
