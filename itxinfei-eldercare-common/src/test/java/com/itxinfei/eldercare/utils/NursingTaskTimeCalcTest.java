package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 护理任务时间计算回归测试。
 *
 * <p>本测试固化本次修复的三处时间计算缺陷，防止回归：
 * <ol>
 *   <li>月末日期拼装混用年/月/日来源，跨月时会拼出非法日期（如 2 月 31 日）；</li>
 *   <li>日频次间隔用 {@code 23:59 +1s} 取 {@code getHour()} 恒为 0，得到负间隔；</li>
 *   <li>周频次间隔用 {@code getDayOfYear()} 相减，跨年时得到巨大负数。</li>
 * </ol>
 * 这些计算逻辑位于 {@code NursingTaskServiceImpl}（itxinfei-eldercare-service 模块），
 * 该模块的测试需要完整 Spring 上下文与数据库，无法在单测中直接调用，
 * 因此此处以等价算法固化「修复后应满足的性质」。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("护理任务时间计算")
class NursingTaskTimeCalcTest {

    /**
     * 修复后的月末计算：统一以 startTime 所在自然月为准。
     */
    private LocalDateTime monthEnd(LocalDateTime startTime) {
        LocalDate d = startTime.toLocalDate();
        return LocalDateTime.of(d.withDayOfMonth(d.lengthOfMonth()), LocalTime.of(23, 59));
    }

    /**
     * 修复后的日频次间隔：按当天剩余小时数均分。
     */
    private long dailySpanHours(LocalDateTime executionTime, int frequency) {
        LocalDateTime dayEnd = LocalDateTime.of(executionTime.toLocalDate(), LocalTime.of(23, 59));
        long remain = Duration.between(executionTime, dayEnd.plusMinutes(1)).toHours();
        return remain <= 0 ? 0 : remain / frequency;
    }

    /**
     * 修复后的周频次间隔：用 toEpochDay 相减。
     */
    private long weekSpanDays(LocalDateTime executionTime, LocalDateTime dayEndTime, int frequency) {
        long span = dayEndTime.toLocalDate().toEpochDay() - executionTime.toLocalDate().toEpochDay();
        if (span <= 0 || frequency <= 0) {
            return 0;
        }
        return span / frequency;
    }

    @Test
    @DisplayName("月末计算：2月不会拼出31日")
    void monthEnd_february_isValid() {
        LocalDateTime feb = LocalDateTime.of(2026, 2, 10, 9, 0);
        assertEquals(28, monthEnd(feb).getDayOfMonth());
        assertEquals(2, monthEnd(feb).getMonthValue());
    }

    @Test
    @DisplayName("月末计算：闰年2月为29日")
    void monthEnd_leapFebruary() {
        LocalDateTime feb = LocalDateTime.of(2024, 2, 10, 9, 0);
        assertEquals(29, monthEnd(feb).getDayOfMonth());
    }

    @Test
    @DisplayName("月末计算：31天月份")
    void monthEnd_longMonth() {
        LocalDateTime aug = LocalDateTime.of(2026, 8, 3, 9, 0);
        assertEquals(31, monthEnd(aug).getDayOfMonth());
    }

    @Test
    @DisplayName("日频次间隔恒为非负（修复前恒为负）")
    void dailySpan_neverNegative() {
        for (int hour = 0; hour < 24; hour++) {
            for (int freq = 1; freq <= 4; freq++) {
                long span = dailySpanHours(LocalDateTime.of(2026, 8, 10, hour, 0), freq);
                assertTrue(span >= 0, "hour=" + hour + ", freq=" + freq + " 得到负间隔");
            }
        }
    }

    @Test
    @DisplayName("日频次：早8点、一天3次，间隔5小时且不跨天")
    void dailySpan_morningThreeTimes() {
        LocalDateTime start = LocalDateTime.of(2026, 8, 10, 8, 0);
        long span = dailySpanHours(start, 3);
        assertEquals(5, span);
        // 第3次执行仍在当天
        assertEquals(start.toLocalDate(), start.plusHours(span * 2).toLocalDate());
    }

    @Test
    @DisplayName("周频次跨年不再产生负数（修复前为 -358）")
    void weekSpan_acrossYearBoundary() {
        LocalDateTime exec = LocalDateTime.of(2026, 12, 28, 9, 0);
        LocalDateTime end = LocalDateTime.of(2027, 1, 4, 23, 59);
        long span = weekSpanDays(exec, end, 2);
        assertTrue(span >= 0, "跨年周频次出现负间隔");
        assertEquals(3, span);
    }

    @Test
    @DisplayName("周频次：同年内一周2次，间隔3天")
    void weekSpan_sameYear() {
        LocalDateTime exec = LocalDateTime.of(2026, 8, 3, 9, 0);
        LocalDateTime end = LocalDateTime.of(2026, 8, 10, 23, 59);
        assertEquals(3, weekSpanDays(exec, end, 2));
    }

    @Test
    @DisplayName("频次为0或时间倒挂时返回0，不抛除零异常")
    void weekSpan_defensive() {
        LocalDateTime exec = LocalDateTime.of(2026, 8, 10, 9, 0);
        assertEquals(0, weekSpanDays(exec, LocalDateTime.of(2026, 8, 3, 23, 59), 2));
        assertEquals(0, weekSpanDays(exec, LocalDateTime.of(2026, 8, 17, 23, 59), 0));
    }
}
