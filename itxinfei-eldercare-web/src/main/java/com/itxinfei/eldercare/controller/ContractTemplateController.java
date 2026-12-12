package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.ContractTemplate;
import com.itxinfei.eldercare.service.ContractTemplateService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 合同模板 Controller（FR-3.20.01 / 14.5.94，建议值待 Q-181/Q-182）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/contractTemplate")
@Api(tags = "合同模板")
@Validated
public class ContractTemplateController {

    @Resource
    private ContractTemplateService contractTemplateService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<ContractTemplate>> page(ContractTemplate query,
                                                               @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                               @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(contractTemplateService.page(query, pageNum, pageSize));
    }

    @GetMapping("/list")
    @ApiOperation(value = "全部列表")
    public ResponseResult<List<ContractTemplate>> list(ContractTemplate query) {
        return ResponseResult.success(contractTemplateService.list(query));
    }

    @GetMapping("/enabled-list")
    @ApiOperation(value = "启用状态模板列表（续签扫描用）")
    public ResponseResult<List<ContractTemplate>> enabledList() {
        return ResponseResult.success(contractTemplateService.enabledList());
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<ContractTemplate> getInfo(@PathVariable Long id) {
        return ResponseResult.success(contractTemplateService.getById(id));
    }

@OperationLog(module = "合同管理", operation = "新增合同模板")
@PostMapping
@ApiOperation(value = "新增（草稿）")
    public ResponseResult add(@RequestBody ContractTemplate entity) {
        contractTemplateService.add(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "合同管理", operation = "修改合同模板")
@PutMapping
@ApiOperation(value = "修改")
    public ResponseResult edit(@RequestBody ContractTemplate entity) {
        contractTemplateService.edit(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "合同管理", operation = "删除合同模板")
@DeleteMapping("/{ids}")
@ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        contractTemplateService.delete(ids);
        return ResponseResult.success();
    }

    @OperationLog(module = "合同管理", operation = "发布合同模板")
@PostMapping("/{id}/publish")
    @ApiOperation(value = "发布（版本末位 +1）")
    public ResponseResult publish(@PathVariable Long id) {
        contractTemplateService.publish(id);
        return ResponseResult.success();
    }

    @OperationLog(module = "合同管理", operation = "停用合同模板")
@PostMapping("/{id}/disable")
    @ApiOperation(value = "停用")
    public ResponseResult disable(@PathVariable Long id) {
        contractTemplateService.disable(id);
        return ResponseResult.success();
    }

    @OperationLog(module = "合同管理", operation = "启用合同模板")
@PostMapping("/{id}/enable")
    @ApiOperation(value = "重新启用")
    public ResponseResult enable(@PathVariable Long id) {
        contractTemplateService.enable(id);
        return ResponseResult.success();
    }
}
