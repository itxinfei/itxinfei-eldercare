package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ObjectUtil#equalsAny(Object, Object...)} 扩展工具单元测试。
 *
 * <p>固化「任一相等即返回 true、空列表返回 false、null 安全」的边界行为，防止误判。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("ObjectUtil 扩展工具")
class ObjectUtilTest {

    @Test
    @DisplayName("equalsAny：命中任一元素返回 true")
    void equalsAny_match() {
        assertTrue(ObjectUtil.equalsAny("b", "a", "b", "c"));
        assertTrue(ObjectUtil.equalsAny(1, 1, 2, 3));
        assertTrue(ObjectUtil.equalsAny(null, "x", null));
    }

    @Test
    @DisplayName("equalsAny：全部不相等返回 false")
    void equalsAny_noMatch() {
        assertFalse(ObjectUtil.equalsAny("z", "a", "b", "c"));
        assertFalse(ObjectUtil.equalsAny(9, 1, 2, 3));
    }

    @Test
    @DisplayName("equalsAny：空数组返回 false（不抛异常）")
    void equalsAny_emptyArgs() {
        assertFalse(ObjectUtil.equalsAny("a"));
        assertFalse(ObjectUtil.equalsAny("a", (Object[]) null));
    }

    @Test
    @DisplayName("equalsAny：obj1 为 null 且无可匹配项返回 false")
    void equalsAny_nullObjNoMatch() {
        assertFalse(ObjectUtil.equalsAny(null, "a", "b"));
    }
}
