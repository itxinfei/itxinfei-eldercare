package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link BillAmountCalc} 账单金额纯计算工具单元测试。
 *
 * <p>固化退住清算 / 月度账单分摊 / 应退计算等易错公式，防止金额逻辑回归。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("BillAmountCalc 账单金额计算")
class BillAmountCalcTest {

    @Test
    @DisplayName("nullToZero：null 返回 ZERO，非 null 原样返回")
    void nullToZero_safe() {
        assertEquals(BigDecimal.ZERO, BillAmountCalc.nullToZero(null));
        assertEquals(new BigDecimal("10.50"), BillAmountCalc.nullToZero(new BigDecimal("10.50")));
    }

    @Test
    @DisplayName("monthlyProratedCost：按比例分摊（月付 3000 / 30 天 * 10 天 = 1000）")
    void monthlyProratedCost_basic() {
        BigDecimal result = BillAmountCalc.monthlyProratedCost(new BigDecimal("3000"), 30, 10);
        assertEquals(0, result.compareTo(new BigDecimal("1000.0000")), "按比例分摊结果应约为 1000");
    }

    @Test
    @DisplayName("monthlyProratedCost：跨月边界（1月31天，扣 1 天应约为月付/31）")
    void monthlyProratedCost_crossMonth() {
        // 1 月有 31 天，扣 1 天：3000 / 31 ≈ 96.77
        BigDecimal result = BillAmountCalc.monthlyProratedCost(new BigDecimal("3000"), 31, 1);
        assertTrue(result.compareTo(new BigDecimal("96")) > 0);
        assertTrue(result.compareTo(new BigDecimal("97")) < 0);
    }

    @Test
    @DisplayName("monthlyProratedCost：totalDays<=0 返回 ZERO（防除零异常）")
    void monthlyProratedCost_zeroTotalDays() {
        assertEquals(BigDecimal.ZERO, BillAmountCalc.monthlyProratedCost(new BigDecimal("3000"), 0, 10));
        assertEquals(BigDecimal.ZERO, BillAmountCalc.monthlyProratedCost(new BigDecimal("3000"), -5, 10));
    }

    @Test
    @DisplayName("monthlyProratedCost：全额（扣满总天数 = 月付）")
    void monthlyProratedCost_fullMonth() {
        BigDecimal result = BillAmountCalc.monthlyProratedCost(new BigDecimal("3000"), 30, 30);
        assertEquals(0, result.compareTo(new BigDecimal("3000")), "扣满整月应等于月付");
    }

    @Test
    @DisplayName("proratedDays：跨年/跨月间隔天数正确")
    void proratedDays_interval() {
        assertEquals(10, BillAmountCalc.proratedDays(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 11)));
        // 跨年：2025-12-31 -> 2026-01-02 = 2 天
        assertEquals(2, BillAmountCalc.proratedDays(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 2)));
        // 逆序返回负数
        assertEquals(-5, BillAmountCalc.proratedDays(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 5)));
    }

    @Test
    @DisplayName("proratedDays：null 入参返回 0")
    void proratedDays_nullSafe() {
        assertEquals(0, BillAmountCalc.proratedDays(null, LocalDate.now()));
        assertEquals(0, BillAmountCalc.proratedDays(LocalDate.now(), null));
    }

    @Test
    @DisplayName("dueBackAmount：已付>应付时返回应退（paid - cost）")
    void dueBackAmount_positive() {
        BigDecimal result = BillAmountCalc.dueBackAmount(new BigDecimal("5000"), new BigDecimal("3000"));
        assertEquals(0, result.compareTo(new BigDecimal("2000")), "应退 = 已付 - 应付");
    }

    @Test
    @DisplayName("dueBackAmount：已付<=应付时返回 ZERO（不退费）")
    void dueBackAmount_nonPositiveReturnsZero() {
        assertEquals(BigDecimal.ZERO, BillAmountCalc.dueBackAmount(new BigDecimal("3000"), new BigDecimal("5000")));
        assertEquals(BigDecimal.ZERO, BillAmountCalc.dueBackAmount(new BigDecimal("3000"), new BigDecimal("3000")));
    }

    @Test
    @DisplayName("dueBackAmount：null 兜底不参与运算")
    void dueBackAmount_nullSafe() {
        // 已付为 null（视为0）、应付 100 -> 0 - 100 < 0 -> 不退费
        assertEquals(BigDecimal.ZERO, BillAmountCalc.dueBackAmount(null, new BigDecimal("100")));
        // 已付 100、应付为 null（视为0） -> 100 - 0 = 100 应退
        assertEquals(0, BillAmountCalc.dueBackAmount(new BigDecimal("100"), null).compareTo(new BigDecimal("100")));
    }

    @Test
    @DisplayName("depositDeductions：押金>欠费时返回扣减额（deposit - arrears）")
    void depositDeductions_positive() {
        BigDecimal result = BillAmountCalc.depositDeductions(new BigDecimal("2000"), new BigDecimal("500"));
        assertEquals(0, result.compareTo(new BigDecimal("1500")), "押金扣减 = 押金 - 欠费");
    }

    @Test
    @DisplayName("depositDeductions：押金<=欠费时返回 ZERO（不反向补差）")
    void depositDeductions_nonPositiveReturnsZero() {
        assertEquals(BigDecimal.ZERO, BillAmountCalc.depositDeductions(new BigDecimal("500"), new BigDecimal("2000")));
        assertEquals(BigDecimal.ZERO, BillAmountCalc.depositDeductions(new BigDecimal("500"), new BigDecimal("500")));
    }

    @Test
    @DisplayName("depositDeductions：null 兜底")
    void depositDeductions_nullSafe() {
        // 押金为 null（视为0）、欠费 100 -> 0 - 100 < 0 -> 不扣减
        assertEquals(BigDecimal.ZERO, BillAmountCalc.depositDeductions(null, new BigDecimal("100")));
        // 押金 100、欠费为 null（视为0） -> 100 - 0 = 100 扣减
        assertEquals(0, BillAmountCalc.depositDeductions(new BigDecimal("100"), null).compareTo(new BigDecimal("100")));
    }
}
