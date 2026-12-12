package com.itxinfei.eldercare.service.impl;

import com.itxinfei.eldercare.entity.OpsRuleConfig;
import com.itxinfei.eldercare.mapper.OpsRuleConfigLogMapper;
import com.itxinfei.eldercare.mapper.OpsRuleConfigMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * {@link OpsRuleConfigServiceImpl} 配置读取单元测试。
 *
 * <p>固化 14.5.112 F12「配置优先 + 默认兜底」：命中解析、缓存命中、未配置 / 停用 / 字段缺失 /
 * 解析失败一律返回代码默认值，不抛异常。
 *
 * @author itxinfei-eldercare
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("运营规则配置读取（配置优先 + 默认兜底）")
class OpsRuleConfigServiceImplTest {

    @Mock
    private OpsRuleConfigMapper configMapper;
    @Mock
    private OpsRuleConfigLogMapper logMapper;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private ValueOperations<String, Object> valueOps;

    @InjectMocks
    private OpsRuleConfigServiceImpl service;

    private void mockCache(String cached) {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenReturn(cached);
    }

    private OpsRuleConfig rule(String code, String status, String value) {
        OpsRuleConfig entity = new OpsRuleConfig();
        entity.setRuleCode(code);
        entity.setStatus(status);
        entity.setRuleValue(value);
        return entity;
    }

    @Test
    @DisplayName("命中：解析 JSON 字段")
    void getInt_hit() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.cancel.max.count"))
                .thenReturn(rule("reservation.cancel.max.count", "0", "{\"max\":5}"));
        assertEquals(5, service.getInt("reservation.cancel.max.count", "max", 3));
    }

    @Test
    @DisplayName("缓存命中：直接返回，不查库")
    void getInt_fromCache() {
        mockCache("{\"hours\":4}");
        assertEquals(4, service.getInt("reservation.expire.hours", "hours", 1));
    }

    @Test
    @DisplayName("未配置：返回默认值")
    void getInt_missingRule() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.expire.hours")).thenReturn(null);
        assertEquals(1, service.getInt("reservation.expire.hours", "hours", 1));
    }

    @Test
    @DisplayName("停用：返回默认值")
    void getInt_disabled() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.expire.hours"))
                .thenReturn(rule("reservation.expire.hours", "1", "{\"hours\":4}"));
        assertEquals(1, service.getInt("reservation.expire.hours", "hours", 1));
    }

    @Test
    @DisplayName("解析失败：返回默认值，不抛异常")
    void getInt_invalidJson() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.expire.hours"))
                .thenReturn(rule("reservation.expire.hours", "0", "not-json"));
        assertEquals(1, service.getInt("reservation.expire.hours", "hours", 1));
    }

    @Test
    @DisplayName("字段缺失：返回默认值")
    void getInt_missingField() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.expire.hours"))
                .thenReturn(rule("reservation.expire.hours", "0", "{\"other\":2}"));
        assertEquals(1, service.getInt("reservation.expire.hours", "hours", 1));
    }

    @Test
    @DisplayName("getString 命中：返回字符串字段")
    void getString_hit() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.cancel.window"))
                .thenReturn(rule("reservation.cancel.window", "0", "{\"window\":\"7D\"}"));
        assertEquals("7D", service.getString("reservation.cancel.window", "window", "TODAY"));
    }

    @Test
    @DisplayName("getString 未配置：返回默认值")
    void getString_missingRule() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.cancel.window")).thenReturn(null);
        assertEquals("TODAY", service.getString("reservation.cancel.window", "window", "TODAY"));
    }

    @Test
    @DisplayName("getString 解析失败：返回默认值，不抛异常")
    void getString_invalidJson() {
        mockCache(null);
        when(configMapper.selectByCode("reservation.cancel.window"))
                .thenReturn(rule("reservation.cancel.window", "0", "not-json"));
        assertEquals("TODAY", service.getString("reservation.cancel.window", "window", "TODAY"));
    }
}
