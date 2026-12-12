package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.ContractRenewal;
import com.itxinfei.eldercare.service.ContractRenewalService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * 合同续签 Controller（FR-3.20.02 / 14.5.95，建议值待 Q-184/Q-185/Q-186）
 * 口径拍板：不动 contract 表；支持定时任务 + 立即扫描双触发。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/contractRenewal")
@Api(tags = "合同续签")
@Validated
public class ContractRenewalController {

    @Resource
    private ContractRenewalService contractRenewalService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<ContractRenewal>> page(ContractRenewal query,
                                                              @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                              @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(contractRenewalService.page(query, pageNum, pageSize));
    }

    @GetMapping("/pending")
    @ApiOperation(value = "待确认列表（status=0）")
    public ResponseResult<PageResponse<ContractRenewal>> pending(ContractRenewal query,
                                                                 @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                                 @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(contractRenewalService.pending(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<ContractRenewal> getInfo(@PathVariable Long id) {
        return ResponseResult.success(contractRenewalService.getById(id));
    }

    @OperationLog(module = "合同管理", operation = "立即扫描续签")
@PostMapping("/scan")
    @ApiOperation(value = "立即扫描（生成待确认续签单，幂等）")
    public ResponseResult<Map<String, Object>> scan() {
        return ResponseResult.success(contractRenewalService.scan());
    }

    @OperationLog(module = "合同管理", operation = "确认或关闭续签单")
@PostMapping("/{id}/confirm")
    @ApiOperation(value = "确认（pass=true→已确认 / pass=false→已关闭，关闭必填原因）")
    public ResponseResult confirm(@PathVariable Long id,
                                  @RequestParam boolean pass,
                                  @RequestParam(required = false) String remark) {
        contractRenewalService.confirm(id, pass, remark);
        return ResponseResult.success();
    }

    @OperationLog(module = "合同管理", operation = "删除续签单")
@DeleteMapping("/{ids}")
    @ApiOperation(value = "删除（逻辑删除；已确认不可删）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        contractRenewalService.delete(ids);
        return ResponseResult.success();
    }
}
