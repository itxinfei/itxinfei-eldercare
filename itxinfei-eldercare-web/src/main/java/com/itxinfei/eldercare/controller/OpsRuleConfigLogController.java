package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.OpsRuleConfigLog;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

/**
 * 配置变更审计 Controller（14.5.113 / FR-3.21.04）
 * 只读：不提供新增/修改/删除接口；权限码建议 ops:log:list。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/ops/log")
@Api(tags = "配置变更审计")
public class OpsRuleConfigLogController {

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @GetMapping("/page")
    @ApiOperation(value = "审计流水分页")
    public ResponseResult page(OpsRuleConfigLog query,
                               @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                               @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        PageResponse<OpsRuleConfigLog> page = opsRuleConfigService.logPage(query, pageNum, pageSize);
        return ResponseResult.success(page);
    }
}
