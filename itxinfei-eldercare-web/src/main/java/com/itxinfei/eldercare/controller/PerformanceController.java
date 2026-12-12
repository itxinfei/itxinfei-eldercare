package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.PerformanceSaveDto;
import com.itxinfei.eldercare.entity.PerformanceSuggested;
import com.itxinfei.eldercare.service.PerformanceService;
import com.itxinfei.eldercare.vo.PerformanceVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

import java.util.Map;

/**
 * 绩效 Controller（14.5.101 / FR-3.24.02）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/performance")
@Api(tags = "绩效考核")
@Validated
public class PerformanceController {

    @Resource
    private PerformanceService performanceService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<PerformanceVo>> page(PerformanceSuggested query,
                                                           @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                           @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(performanceService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<PerformanceVo> detail(@PathVariable Long id) {
        return ResponseResult.success(performanceService.detail(id));
    }

    @GetMapping("/rules")
    @ApiOperation(value = "当前权重与评级阈值（配置优先、代码兜底）")
    public ResponseResult<Map<String, Object>> rules() {
        return ResponseResult.success(performanceService.rules());
    }

    @OperationLog(module = "员工人事", operation = "提交绩效评分")
    @PostMapping
    @ApiOperation(value = "提交评分（加权计算总分与评级，存草稿）")
    public ResponseResult<Long> save(@RequestBody PerformanceSaveDto dto) {
        return ResponseResult.success("保存成功", performanceService.save(dto));
    }

    @OperationLog(module = "员工人事", operation = "修改绩效评分")
    @PutMapping
    @ApiOperation(value = "修改评分（仅草稿可改）")
    public ResponseResult update(@RequestBody PerformanceSaveDto dto) {
        performanceService.update(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "确认绩效评分")
    @PutMapping("/{id}/confirm")
    @ApiOperation(value = "确认评分（CAS 0→1，确认后不可再改）")
    public ResponseResult confirm(@PathVariable Long id) {
        performanceService.confirm(id);
        return ResponseResult.success();
    }
}
