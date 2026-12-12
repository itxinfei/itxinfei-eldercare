package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.Inbound;
import com.itxinfei.eldercare.service.MaterialStockService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * 入库单 Controller（FR-3.19.02 / 14.5.88；状态机 0 待质检 / 1 质检通过 / 2 质检驳回，建议值待 Q-168）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/inbound")
@Api(tags = "入库单")
@Validated
public class InboundController {

    @Resource
    private MaterialStockService materialStockService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<Inbound>> page(Inbound query,
                                                      @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                      @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialStockService.inboundPage(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情（含明细）")
    public ResponseResult<Inbound> getInfo(@PathVariable Long id) {
        return ResponseResult.success(materialStockService.inboundDetail(id));
    }

@OperationLog(module = "物资管理", operation = "新增入库单")
@PostMapping
@ApiOperation(value = "新增（待质检）")
    public ResponseResult add(@RequestBody Inbound entity) {
        materialStockService.addInbound(entity);
        return ResponseResult.success();
    }

    @OperationLog(module = "物资管理", operation = "入库质检")
@PostMapping("/{id}/quality-check")
    @ApiOperation(value = "质检（1 通过 → 库存增加 / 2 驳回）")
    public ResponseResult qualityCheck(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object result = body.get("qualityResult");
        Integer qualityResult = result == null ? null : Integer.valueOf(result.toString());
        Object remark = body.get("remark");
        materialStockService.qualityCheck(id, qualityResult, remark == null ? null : remark.toString());
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "删除入库单")
@DeleteMapping("/{ids}")
@ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        materialStockService.deleteInbounds(ids);
        return ResponseResult.success();
    }
}
