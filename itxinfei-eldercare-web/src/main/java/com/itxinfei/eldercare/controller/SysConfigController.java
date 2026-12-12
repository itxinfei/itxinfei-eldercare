package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.SysConfigDto;
import com.itxinfei.eldercare.entity.SysConfig;
import com.itxinfei.eldercare.service.SysConfigService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

/**
 * 系统参数 Controller（14.5.91 / FR-3.21.02）
 * 权限码建议：sys:config:list/add/edit/remove（项目当前用拦截器鉴权，未启用方法级注解）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/config")
@Api(tags = "系统参数")
@Validated
public class SysConfigController {

    @Resource
    private SysConfigService sysConfigService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult page(SysConfig query,
                               @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                               @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        PageResponse<SysConfig> page = sysConfigService.page(query, pageNum, pageSize);
        return ResponseResult.success(page);
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult getInfo(@PathVariable Long id) {
        return ResponseResult.success(sysConfigService.getById(id));
    }

    @GetMapping("/value")
    @ApiOperation(value = "按 key 读取参数值（运行时）")
    public ResponseResult getValue(@RequestParam String key) {
        return ResponseResult.success(sysConfigService.getValue(key));
    }

    @PostMapping
    @ApiOperation(value = "新增")
    public ResponseResult add(@Valid @RequestBody SysConfigDto dto) {
        sysConfigService.save(dto);
        return ResponseResult.success("已保存");
    }

    @PutMapping
    @ApiOperation(value = "修改")
    public ResponseResult edit(@Valid @RequestBody SysConfigDto dto) {
        sysConfigService.update(dto);
        return ResponseResult.success("已保存");
    }

    @DeleteMapping("/{ids}")
    @ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        sysConfigService.remove(ids);
        return ResponseResult.success("已删除");
    }
}
