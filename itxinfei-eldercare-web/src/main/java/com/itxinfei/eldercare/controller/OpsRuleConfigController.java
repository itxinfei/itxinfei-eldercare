package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.OpsRuleConfigDto;
import com.itxinfei.eldercare.entity.OpsRuleConfig;
import com.itxinfei.eldercare.entity.OpsRuleConfigLog;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.vo.OpsRuleConfigVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

/**
 * 运营规则配置 Controller（14.5.112 / FR-3.21.03）
 * 权限码建议：ops:rule:list / query / add / edit / remove（项目当前用拦截器鉴权，未启用方法级注解）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/ops/rule")
@Api(tags = "运营规则配置")
@Validated
public class OpsRuleConfigController {

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @GetMapping("/list")
    @ApiOperation(value = "条件列表")
    public ResponseResult list(OpsRuleConfig query) {
        return ResponseResult.success(opsRuleConfigService.selectList(query));
    }

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult page(OpsRuleConfig query,
                               @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                               @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        PageResponse<OpsRuleConfigVo> page = opsRuleConfigService.pageList(query, pageNum, pageSize);
        return ResponseResult.success(page);
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult getInfo(@PathVariable Long id) {
        return ResponseResult.success(opsRuleConfigService.getById(id));
    }

    @PostMapping
    @ApiOperation(value = "新增")
    public ResponseResult add(@Valid @RequestBody OpsRuleConfigDto dto) {
        opsRuleConfigService.save(dto);
        return ResponseResult.success("已保存并即时生效");
    }

    @PutMapping
    @ApiOperation(value = "修改")
    public ResponseResult edit(@Valid @RequestBody OpsRuleConfigDto dto) {
        opsRuleConfigService.update(dto);
        return ResponseResult.success("已保存并即时生效");
    }

    @DeleteMapping("/{ids}")
    @ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        opsRuleConfigService.remove(ids);
        return ResponseResult.success();
    }

    @GetMapping("/history")
    @ApiOperation(value = "变更历史")
    public ResponseResult history(@RequestParam String ruleCode) {
        List<OpsRuleConfigLog> list = opsRuleConfigService.history(ruleCode);
        return ResponseResult.success(list);
    }
}
