package com.itxinfei.eldercare.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 看板统计 Mapper。
 * <p>
 * 修改点：新增——为管理端 dashboard 提供真实聚合统计（收益/退款/入退/服务），
 * 替代 MiddleChart 原有的演示数据（TODAY_NUM_A 等静态常量）。
 */
@Mapper
public interface DashboardMapper {

    /**
     * 按小时聚合收益金额（当日交易，成功状态）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {hour, amount}
     */
    List<Map<String, Object>> selectIncomeByHour(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按天聚合收益金额（周/月维度）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {day, amount}
     */
    List<Map<String, Object>> selectIncomeByDay(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按小时聚合退款金额（当日）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {hour, amount}
     */
    List<Map<String, Object>> selectRefundByHour(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按天聚合退款金额（周/月维度）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {day, amount}
     */
    List<Map<String, Object>> selectRefundByDay(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按小时统计入住申请数（当日）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {hour, cnt}
     */
    List<Map<String, Object>> selectCheckInByHour(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按天统计入住申请数（周/月维度）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {day, cnt}
     */
    List<Map<String, Object>> selectCheckInByDay(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按小时统计退住申请数（当日）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {hour, cnt}
     */
    List<Map<String, Object>> selectRetreatByHour(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按天统计退住申请数（周/月维度）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {day, cnt}
     */
    List<Map<String, Object>> selectRetreatByDay(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按小时统计服务任务数（当日）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {hour, cnt}
     */
    List<Map<String, Object>> selectTaskByHour(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 按天统计服务任务数（周/月维度）。
     *
     * @param start 开始时间
     * @param end   结束时间
     * @return list of {day, cnt}
     */
    List<Map<String, Object>> selectTaskByDay(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

}
