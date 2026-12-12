package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.LoginLog;
import com.itxinfei.eldercare.service.LoginLogService;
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
 * 登录日志查询 Controller（FR-3.22.02 / 14.5.93，建议值待 Q-179/Q-180）
 *
 * <p>仅追加只读：不提供新增/修改/删除接口（防篡改口径，Q-180 待确认）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/login-log")
@Api(tags = "登录日志")
@Validated
public class LoginLogController {

    @Resource
    private LoginLogService loginLogService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<LoginLog>> page(LoginLog query,
                                                       @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                       @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(loginLogService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<LoginLog> getInfo(@PathVariable Long id) {
        return ResponseResult.success(loginLogService.getById(id));
    }
}
