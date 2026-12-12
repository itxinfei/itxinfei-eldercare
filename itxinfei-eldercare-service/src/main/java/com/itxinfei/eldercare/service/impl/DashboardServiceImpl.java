package com.itxinfei.eldercare.service.impl;

import com.itxinfei.eldercare.mapper.DashboardMapper;
import com.itxinfei.eldercare.service.DashboardService;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 看板统计服务实现。
 * <p>
 * 修改点：新增——按 今日(24 点位)/本周(7 点位)/本月(当月天数点位) 三个时间窗，
 * 从 trading/refund_record/check_in/retreat/nursing_task 聚合真实数据，
+     * 返回结构与 MiddleChart 数据常量（TODAY_NUM_A 等）一致。
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    /** 交易成功状态（TradingEnum.TRADING_STATE_SUCCEED） */
    private static final int TRADING_STATE_SUCCEED = 1006;

    @Resource
    private DashboardMapper dashboardMapper;

    @Override
    public Map<String, Object> statistics() {
        LocalDateTime now = LocalDateTime.now();
        // 今日 0 点
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        // 本周一 0 点
        LocalDateTime weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).atStartOfDay();
        // 本月 1 号 0 点
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        // 下月 1 号 0 点（月窗上界）
        LocalDateTime nextMonthStart = LocalDate.now().plusMonths(1).withDayOfMonth(1).atStartOfDay();

        Map<String, Object> result = new LinkedHashMap<>();

        // 收益（收入/退款）
        Map<String, Object> income = new LinkedHashMap<>();
        income.put("today", buildIncomeData(
                dashboardMapper.selectIncomeByHour(todayStart, now),
                dashboardMapper.selectRefundByHour(todayStart, now), 24, LocalTime.MIN, false));
        income.put("week", buildIncomeData(
                dashboardMapper.selectIncomeByDay(weekStart, now),
                dashboardMapper.selectRefundByDay(weekStart, now), 7, null, true));
        income.put("month", buildIncomeData(
                dashboardMapper.selectIncomeByDay(monthStart, nextMonthStart),
                dashboardMapper.selectRefundByDay(monthStart, nextMonthStart),
                LocalDate.now().lengthOfMonth(), null, false));
        result.put("income", income);

        // 入退（入住数/退住数）
        Map<String, Object> earning = new LinkedHashMap<>();
        earning.put("today", buildEarningData(
                dashboardMapper.selectCheckInByHour(todayStart, now),
                dashboardMapper.selectRetreatByHour(todayStart, now), 24, false));
        earning.put("week", buildEarningData(
                dashboardMapper.selectCheckInByDay(weekStart, now),
                dashboardMapper.selectRetreatByDay(weekStart, now), 7, true));
        earning.put("month", buildEarningData(
                dashboardMapper.selectCheckInByDay(monthStart, nextMonthStart),
                dashboardMapper.selectRetreatByDay(monthStart, nextMonthStart),
                LocalDate.now().lengthOfMonth(), false));
        result.put("earning", earning);

        // 服务任务数（今日/周/月点位）
        Map<String, Object> serve = new LinkedHashMap<>();
        serve.put("today", buildServeData(dashboardMapper.selectTaskByHour(todayStart, now), 24, false));
        serve.put("week", buildServeData(dashboardMapper.selectTaskByDay(weekStart, now), 7, true));
        serve.put("month", buildServeData(
                dashboardMapper.selectTaskByDay(monthStart, nextMonthStart),
                LocalDate.now().lengthOfMonth(), false));
        result.put("serve", serve);

        return result;
    }

    /**
     * 组装收益数据 {incomeData:[], refundData:[]}
     */
    private Map<String, Object> buildIncomeData(List<Map<String, Object>> incomeRows,
                                                List<Map<String, Object>> refundRows,
                                                int points, LocalTime base, boolean weekMode) {
        BigDecimal[] income = fillPoints(incomeRows, points, base, weekMode);
        BigDecimal[] refund = fillPoints(refundRows, points, base, weekMode);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("incomeData", income);
        data.put("refundData", refund);
        return data;
    }

    /**
     * 组装入退数据 {incomeData:[入住数], refundData:[退住数]}
     */
    private Map<String, Object> buildEarningData(List<Map<String, Object>> checkInRows,
                                                 List<Map<String, Object>> retreatRows,
                                                 int points, boolean weekMode) {
        BigDecimal[] checkIn = fillPoints(checkInRows, points, null, weekMode);
        BigDecimal[] retreat = fillPoints(retreatRows, points, null, weekMode);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("incomeData", checkIn);
        data.put("refundData", retreat);
        return data;
    }

    /**
     * 组装服务数据（纯数组点位）
     */
    private BigDecimal[] buildServeData(List<Map<String, Object>> rows, int points, boolean weekMode) {
        return fillPoints(rows, points, null, weekMode);
    }

    /**
     * 将聚合行按 点位 下标填充为定长数组（缺失点位补 0）。
     *
     * @param rows  聚合结果（key: hour/day + amount/cnt）
     * @param points 点位数量
     * @param base   小时窗基准（为 null 时按 day 字段填充）
     * @return 定长数组
     */
    private BigDecimal[] fillPoints(List<Map<String, Object>> rows, int points,
                                    LocalTime base, boolean weekMode) {
        BigDecimal[] arr = new BigDecimal[points];
        for (int i = 0; i < points; i++) {
            arr[i] = BigDecimal.ZERO;
        }
        if (rows == null) {
            return arr;
        }
        for (Map<String, Object> row : rows) {
            int idx;
            if (weekMode) {
                // 周窗：weekday 为 0(周一)-6(周日)，直接作 0-based 下标。
                // 不能用 DAY(月内日期)-1，否则本周数据下标会落在 7 以外被过滤，导致周数据恒为 0。
                Object weekday = row.get("weekday");
                if (weekday == null) {
                    continue;
                }
                idx = ((Number) weekday).intValue();
            } else if (base != null) {
                // 小时窗：hour 为 0-23
                Object hour = row.get("hour");
                if (hour == null) {
                    continue;
                }
                idx = ((Number) hour).intValue();
            } else {
                // 月窗：day 为 1-31，对齐 0-based 下标
                Object day = row.get("day");
                if (day == null) {
                    continue;
                }
                idx = ((Number) day).intValue() - 1;
            }
            if (idx >= 0 && idx < points) {
                Object amount = row.get("amount");
                Object cnt = row.get("cnt");
                arr[idx] = amount != null ? new BigDecimal(String.valueOf(amount))
                        : new BigDecimal(String.valueOf(cnt == null ? 0 : cnt));
            }
        }
        return arr;
    }

}
