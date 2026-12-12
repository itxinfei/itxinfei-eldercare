package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.SafetyEventActionDto;
import com.itxinfei.eldercare.dto.SafetyEventReportDto;
import com.itxinfei.eldercare.entity.SafetyEvent;
import com.itxinfei.eldercare.service.SafetyEventService;
import com.itxinfei.eldercare.vo.SafetyEventDetailVo;
import com.itxinfei.eldercare.vo.SafetyEventReportVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

/**
 * 安全监测事件 Controller（14.5.115 / FR-3.30.04）。
 * <p>
 * 上报端点 POST /report 面向 IoT 平台/模拟端点；当前需携带有效令牌
 * （正式设备接入的鉴权方式待 Q-235 一并定义），硬件识别不在本期。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/safety-event")
@Api(tags = "安全监测事件")
@Validated
public class SafetyEventController {

    @Resource
    private SafetyEventService safetyEventService;

    @PostMapping("/report")
    @ApiOperation(value = "事件上报（窗口内重复上报幂等返回既有事件）")
    public ResponseResult<SafetyEventReportVo> report(@RequestBody SafetyEventReportDto dto) {
        return ResponseResult.success(safetyEventService.report(dto));
    }

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<SafetyEvent>> page(SafetyEvent query,
                                                          @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                          @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(safetyEventService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情（含处置轨迹）")
    public ResponseResult<SafetyEventDetailVo> getInfo(@PathVariable Long id) {
        return ResponseResult.success(safetyEventService.detail(id));
    }

    @OperationLog(module = "安全监测", operation = "处置安全事件")
    @PostMapping("/{id}/handle")
    @ApiOperation(value = "处置：action=1 转人 / 2 解除 / 3 标记误报作废（均留痕）")
    public ResponseResult handle(@PathVariable Long id, @RequestBody SafetyEventActionDto dto) {
        safetyEventService.handle(id, dto);
        return ResponseResult.success();
    }
}
