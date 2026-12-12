package com.itxinfei.eldercare.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * 账单金额纯计算工具类。
 *
 * <p>集中固化养老系统中易错的金额/天数计算公式（退住清算、月度账单分摊、应退计算等），
 * 避免金额逻辑散落在各 Service 大方法内部导致难以单测与回归。所有方法均为无状态静态方法，
 * 不依赖 Spring / DB 上下文，可在任意环境离线单元测试。
 *
 * <p>使用方式：各 Service 在金额计算处直接调用本工具，替代原先内联的重复计算片段。
 *
 * @author itxinfei-eldercare
 */
public final class BillAmountCalc {

    /** 金额运算统一精度（与 BillServiceImpl 既有实现保持一致，避免分摊误差累积）。 */
    private static final int SCALE = 60;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private BillAmountCalc() {
    }

    /**
     * 空值兜底：null 金额统一视为 0。
     *
     * @param value 可能为 null 的金额
     * @return 非 null 则返回原值，null 返回 {@link BigDecimal#ZERO}
     */
    public static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 按天比例分摊月费用。
     * <pre>
     *   本期应付 = （每月应付 / 费用天数）* 实际扣款天数
     * </pre>
     * 用于首月/末月账单的折半计算，避免跨月 {@code getDayOfMonth()} 相减为负的问题。
     *
     * @param monthlyCost 每月应付金额
     * @param totalDays   计费周期总天数（必须 &gt; 0）
     * @param actualDays  实际扣款天数
     * @return 按比例计算的本期应付金额（60 位精度 HALF_UP）
     */
    public static BigDecimal monthlyProratedCost(BigDecimal monthlyCost, int totalDays, int actualDays) {
        if (totalDays <= 0) {
            return BigDecimal.ZERO;
        }
        return nullToZero(monthlyCost)
                .divide(new BigDecimal(totalDays), SCALE, ROUNDING)
                .multiply(new BigDecimal(actualDays));
    }

    /**
     * 计算两个日期之间的实际间隔天数（含跨月/跨年）。
     *
     * @param start 计费开始日期
     * @param end   计费结束日期（通常为清算时刻所在日期）
     * @return 间隔天数，end 早于 start 时返回负数（由调用方决定是否取正）
     */
    public static long proratedDays(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 0L;
        }
        return ChronoUnit.DAYS.between(start, end);
    }

    /**
     * 计算应退金额：已付总额减去实际应付，负数时记为 0（不退费）。
     *
     * @param paid        已付总额（预交款 + 应付）
     * @param currentCost 实际应付
     * @return 应退金额（&ge; 0）
     */
    public static BigDecimal dueBackAmount(BigDecimal paid, BigDecimal currentCost) {
        BigDecimal result = nullToZero(paid).subtract(nullToZero(currentCost));
        return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
    }

    /**
     * 计算押金扣减金额：押金余额减去欠费，负数时记为 0（不反向补差）。
     *
     * @param deposit  押金余额
     * @param arrears  欠费金额
     * @return 押金扣减金额（&ge; 0）
     */
    public static BigDecimal depositDeductions(BigDecimal deposit, BigDecimal arrears) {
        BigDecimal result = nullToZero(deposit).subtract(nullToZero(arrears));
        return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
    }
}
