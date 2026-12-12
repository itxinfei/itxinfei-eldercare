package com.itxinfei.eldercare.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * CareGrade 护理等级枚举单元测试
 */
class CareGradeTest {

    @Test
    void ofTotal_能力完好_边界值() {
        assertEquals(CareGrade.ABLE, CareGrade.ofTotal(0));
        assertEquals(CareGrade.ABLE, CareGrade.ofTotal(10));
    }

    @Test
    void ofTotal_轻度失能_区间() {
        assertEquals(CareGrade.MILD, CareGrade.ofTotal(11));
        assertEquals(CareGrade.MILD, CareGrade.ofTotal(20));
    }

    @Test
    void ofTotal_中度失能_区间() {
        assertEquals(CareGrade.MODERATE, CareGrade.ofTotal(21));
        assertEquals(CareGrade.MODERATE, CareGrade.ofTotal(30));
    }

    @Test
    void ofTotal_中重度失能_区间() {
        assertEquals(CareGrade.MODERATE_SEVERE, CareGrade.ofTotal(31));
        assertEquals(CareGrade.MODERATE_SEVERE, CareGrade.ofTotal(40));
    }

    @Test
    void ofTotal_重度失能_区间及上溢() {
        assertEquals(CareGrade.SEVERE, CareGrade.ofTotal(41));
        assertEquals(CareGrade.SEVERE, CareGrade.ofTotal(50));
        // 超过50按上限截断
        assertEquals(CareGrade.SEVERE, CareGrade.ofTotal(99));
        // 负数按下限截断
        assertEquals(CareGrade.ABLE, CareGrade.ofTotal(-5));
    }

    @Test
    void ofName_正常匹配() {
        assertEquals(CareGrade.MODERATE, CareGrade.ofName("中度失能"));
        assertEquals(CareGrade.MODERATE_SEVERE, CareGrade.ofName("中重度失能"));
    }

    @Test
    void ofName_空值返回null() {
        assertNull(CareGrade.ofName(null));
        assertNull(CareGrade.ofName(""));
        assertNull(CareGrade.ofName("   "));
    }

    @Test
    void ofName_不匹配返回null() {
        assertNull(CareGrade.ofName("不存在的等级"));
    }

    @Test
    void name_与nursingLevel种子对应() {
        // 等级名称需与 nursing_level 种子数据保持一致
        assertEquals("能力完好", CareGrade.ABLE.getName());
        assertEquals("轻度失能", CareGrade.MILD.getName());
        assertEquals("中度失能", CareGrade.MODERATE.getName());
        assertEquals("中重度失能", CareGrade.MODERATE_SEVERE.getName());
        assertEquals("重度失能", CareGrade.SEVERE.getName());
    }
}
