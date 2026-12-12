package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.service.DashboardService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * 看板统计接口（管理端）。
 * <p>
 * 修改点：新增——为 dashboard 首页图表提供真实聚合统计（收益/退款/入退/服务 今日/周/月），
 * 替代 MiddleChart 原有的静态演示数据。
 */
@Api(tags = "看板统计")
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    @Resource
    private DashboardService dashboardService;

    /**
     * 获取看板统计数据。
     *
     * @return 收益/入退/服务 三组 今日/周/月 数据
     */
    @GetMapping("/statistics")
    @ApiOperation("看板统计数据")
    public ResponseResult<Map<String, Object>> statistics() {
        return ResponseResult.success(dashboardService.statistics());
    }

}
