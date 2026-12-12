package com.itxinfei.eldercare.service;

import java.util.Map;

/**
 * 看板统计服务。
 * <p>
 * 修改点：新增——为管理端 dashboard 提供真实聚合统计（收益/退款/入退/服务），
 * 替代 MiddleChart 原有的静态演示数据（TODAY_NUM_A 等）。
 */
public interface DashboardService {

    /**
     * 获取看板统计数据。
     * <p>
     * 返回结构与 MiddleChart 数据常量一致：
     * <pre>
     * {
     *   income:  { today: {incomeData:[24], refundData:[24]}, week: {...}, month: {...} },
     *   earning: { today: {incomeData:[24], refundData:[24]}, week: {...}, month: {...} },
     *   serve:   { today: [...], week: [...], month: [...] }
     * }
     * </pre>
     *
     * @return 看板统计数据
     */
    Map<String, Object> statistics();

}
