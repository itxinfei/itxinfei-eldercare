package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link StringUtils} 纯字符串工具方法的单元测试。
 *
 * <p>该类方法多为静态、无外部依赖，适合单测固化边界行为（null 安全、负数索引裁剪、
 * 集合/字符串空判断等），防止工具方法在重构时回归。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("StringUtils 工具方法")
class StringUtilsTest {

    @Test
    @DisplayName("nvl：value 非空返回 value，否则返回默认值")
    void nvl_returnsValueOrDefault() {
        assertEquals("a", StringUtils.nvl("a", "b"));
        assertEquals("b", StringUtils.nvl(null, "b"));
    }

    @Test
    @DisplayName("isEmpty(String)：null、空白串视为空")
    void isEmpty_string() {
        assertTrue(StringUtils.isEmpty((String) null));
        assertTrue(StringUtils.isEmpty(""));
        assertTrue(StringUtils.isEmpty("   "));
    }

    @Test
    @DisplayName("isNotEmpty(String)：非空串返回 true")
    void isNotEmpty_string() {
        assertTrue(StringUtils.isNotEmpty("x"));
        assertTrue(StringUtils.isNotEmpty("  x  "));
    }

    @Test
    @DisplayName("isEmpty(Collection/Map/Array)：null 或空容器视为空")
    void isEmpty_containerTypes() {
        assertTrue(StringUtils.isEmpty(java.util.Collections.emptyList()));
        assertTrue(StringUtils.isEmpty(java.util.Collections.emptyMap()));
        assertTrue(StringUtils.isEmpty(new Object[0]));
    }

    @Test
    @DisplayName("trim：null 安全返回空串")
    void trim_nullSafe() {
        assertEquals("", StringUtils.trim(null));
        assertEquals("abc", StringUtils.trim("  abc  "));
    }

    @Test
    @DisplayName("substring(str,start)：start 负数从末尾倒数，越界返回空串")
    void substring_singleIndex() {
        assertEquals("llo", StringUtils.substring("hello", 2));
        assertEquals("hello", StringUtils.substring("hello", -5));
        assertEquals("", StringUtils.substring("hello", 10));
        assertEquals("", StringUtils.substring(null, 1));
    }

    @Test
    @DisplayName("substring(str,start,end)：start>end 或越界安全裁剪")
    void substring_range() {
        assertEquals("ell", StringUtils.substring("hello", 1, 4));
        assertEquals("", StringUtils.substring("hello", 4, 1));
        assertEquals("o", StringUtils.substring("hello", -1, 100));
        assertEquals("", StringUtils.substring("hello", 2, -100));
    }

    @Test
    @DisplayName("str2List：正常分隔、过滤空白、trim")
    void str2List_splitsAndFilters() {
        List<String> list = StringUtils.str2List("a,b,, c ,d", ",", true, true);
        assertEquals(4, list.size());
        assertTrue(list.contains("c"));
        assertEquals("a", list.get(0));
    }

    @Test
    @DisplayName("str2List：空串返回空列表（非 null）")
    void str2List_emptyReturnsEmptyList() {
        assertTrue(StringUtils.str2List(null, ",", true, true).isEmpty());
        assertTrue(StringUtils.str2List("", ",", true, true).isEmpty());
    }

    @Test
    @DisplayName("toUnderScoreCase：驼峰转下划线（含连续大写边界）")
    void toUnderScoreCase_camelToUnderScore() {
        assertEquals("hello_world", StringUtils.toUnderScoreCase("helloWorld"));
        assertEquals("hello_world_test", StringUtils.toUnderScoreCase("helloWorldTest"));
        assertNull(StringUtils.toUnderScoreCase(null));
    }

    @Test
    @DisplayName("convertToCamelCase：下划线大写转驼峰")
    void convertToCamelCase_underScoreToCamel() {
        assertEquals("HelloWorld", StringUtils.convertToCamelCase("HELLO_WORLD"));
        assertEquals("UserName", StringUtils.convertToCamelCase("user_name"));
        assertEquals("", StringUtils.convertToCamelCase(null));
        assertEquals("", StringUtils.convertToCamelCase(""));
    }

    @Test
    @DisplayName("toCamelCase：下划线转小驼峰")
    void toCamelCase_underScoreToLowerCamel() {
        assertEquals("userName", StringUtils.toCamelCase("user_name"));
        assertNull(StringUtils.toCamelCase(null));
    }

    @Test
    @DisplayName("inStringIgnoreCase：忽略大小写匹配")
    void inStringIgnoreCase_matchesIgnoringCase() {
        assertTrue(StringUtils.inStringIgnoreCase("AbC", "abc", "def"));
        assertTrue(StringUtils.inStringIgnoreCase("xyz", "abc", "XYZ"));
    }

    @Test
    @DisplayName("getRandom：生成指定长度随机串且字符集安全")
    void getRandom_lengthAndCharset() {
        String r = StringUtils.getRandom(8);
        assertEquals(8, r.length());
        assertTrue(r.matches("[a-z1-9]+"));
    }
}
