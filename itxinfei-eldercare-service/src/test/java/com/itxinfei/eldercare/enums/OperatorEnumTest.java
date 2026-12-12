package com.itxinfei.eldercare.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link OperatorEnum} 阈值比较逻辑的单元测试。
 *
 * <p>固化各运算符的边界语义（防回归）：
 * <ul>
 *   <li>{@code GE}：实现为 {@code Float.compare(threshold, v) >= 0}，即「阈值 >= 实测值」返回 true；</li>
 *   <li>{@code LT}：实现为 {@code Float.compare(threshold, v) < 0}，即「阈值 < 实测值」返回 true。</li>
 * </ul>
 * 注意：方法名为 isOverthreshold，但 GE 的实际语义是「阈值不低于实测值」，测试按当前实现固化，
 * 若业务期望「实测值超阈值」应在实现层统一修正，测试作为回归护栏。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("OperatorEnum 阈值运算符")
class OperatorEnumTest {

    @Test
    @DisplayName("GE：阈值 >= 实测值返回 true")
    void ge_thresholdGreaterOrEqual() {
        assertTrue(OperatorEnum.GE.isOverthreshold(5f, 5f), "相等应返回 true");
        assertTrue(OperatorEnum.GE.isOverthreshold(5f, 3f), "阈值大于实测值应返回 true");
    }

    @Test
    @DisplayName("GE：阈值 < 实测值返回 false")
    void ge_thresholdLessFalse() {
        assertFalse(OperatorEnum.GE.isOverthreshold(3f, 5f), "阈值小于实测值应返回 false");
    }

    @Test
    @DisplayName("LT：阈值 < 实测值返回 true")
    void lt_thresholdLess() {
        assertTrue(OperatorEnum.LT.isOverthreshold(3f, 5f), "阈值小于实测值应返回 true");
        assertTrue(OperatorEnum.LT.isOverthreshold(3f, 3.0001f), "阈值略小于实测值应返回 true");
    }

    @Test
    @DisplayName("LT：阈值 >= 实测值返回 false")
    void lt_thresholdGreaterOrEqualFalse() {
        assertFalse(OperatorEnum.LT.isOverthreshold(5f, 5f), "相等应返回 false");
        assertFalse(OperatorEnum.LT.isOverthreshold(5f, 3f), "阈值大于实测值应返回 false");
    }

    @Test
    @DisplayName("负数与零边界")
    void boundary_negativeAndZero() {
        assertTrue(OperatorEnum.GE.isOverthreshold(0f, -1f));
        assertFalse(OperatorEnum.GE.isOverthreshold(-1f, 0f));
        assertTrue(OperatorEnum.LT.isOverthreshold(-1f, 0f));
        assertFalse(OperatorEnum.LT.isOverthreshold(0f, -1f));
    }
}
