package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.Outbound;
import com.itxinfei.eldercare.service.MaterialStockService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * 出库单 Controller（FR-3.19.02 / 14.5.88；状态机 0 待审批 / 1 已出库 / 2 已驳回，建议值待 Q-168）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/outbound")
@Api(tags = "出库单")
@Validated
public class OutboundController {

    @Resource
    private MaterialStockService materialStockService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<Outbound>> page(Outbound query,
                                                       @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                       @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialStockService.outboundPage(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情（含明细）")
    public ResponseResult<Outbound> getInfo(@PathVariable Long id) {
        return ResponseResult.success(materialStockService.outboundDetail(id));
    }

@OperationLog(module = "物资管理", operation = "新增领用申请")
@PostMapping
@ApiOperation(value = "新增领用申请（待审批）")
    public ResponseResult add(@RequestBody Outbound entity) {
        materialStockService.addOutbound(entity);
        return ResponseResult.success();
    }

    @OperationLog(module = "物资管理", operation = "领用审批")
@PostMapping("/{id}/approve")
    @ApiOperation(value = "审批（pass=true → 库存扣减并出库 / false → 驳回）")
    public ResponseResult approve(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object pass = body.get("pass");
        boolean approved = Boolean.TRUE.equals(pass) || "true".equals(String.valueOf(pass));
        Object reason = body.get("rejectReason");
        materialStockService.approveOutbound(id, approved, reason == null ? null : reason.toString());
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "删除领用申请")
@DeleteMapping("/{ids}")
@ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        materialStockService.deleteOutbounds(ids);
        return ResponseResult.success();
    }
}
