package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.OperationLog;
import com.itxinfei.eldercare.service.OperationLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志查询 Controller（FR-3.22.01 / 14.5.92，建议值待 Q-177/Q-178）
 *
 * <p>仅追加只读：不提供新增/修改/删除接口（防篡改口径，Q-178 待确认）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/operation-log")
@Api(tags = "操作日志")
@Validated
public class OperationLogController {

    @Resource
    private OperationLogService operationLogService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<OperationLog>> page(OperationLog query,
                                                          @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                          @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(operationLogService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<OperationLog> getInfo(@PathVariable Long id) {
        return ResponseResult.success(operationLogService.getById(id));
    }
}
