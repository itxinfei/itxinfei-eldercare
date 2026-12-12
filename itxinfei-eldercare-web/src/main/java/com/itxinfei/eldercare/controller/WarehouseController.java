package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.Warehouse;
import com.itxinfei.eldercare.service.MaterialWarehouseService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 仓库 Controller（FR-3.19.02 / 14.5.88）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/warehouse")
@Api(tags = "仓库")
@Validated
public class WarehouseController {

    @Resource
    private MaterialWarehouseService materialWarehouseService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<Warehouse>> page(Warehouse query,
                                                         @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                         @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialWarehouseService.warehousePage(query, pageNum, pageSize));
    }

    @GetMapping("/list")
    @ApiOperation(value = "全部列表")
    public ResponseResult<List<Warehouse>> list(Warehouse query) {
        return ResponseResult.success(materialWarehouseService.warehouseList(query));
    }

    @GetMapping("/enabled-list")
    @ApiOperation(value = "启用列表（供出入库下拉）")
    public ResponseResult<List<Warehouse>> enabledList() {
        return ResponseResult.success(materialWarehouseService.warehouseEnabledList());
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<Warehouse> getInfo(@PathVariable Long id) {
        return ResponseResult.success(materialWarehouseService.getWarehouse(id));
    }

@OperationLog(module = "物资管理", operation = "新增仓库")
@PostMapping
@ApiOperation(value = "新增")
    public ResponseResult add(@RequestBody Warehouse entity) {
        materialWarehouseService.addWarehouse(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "修改仓库")
@PutMapping
@ApiOperation(value = "修改")
    public ResponseResult edit(@RequestBody Warehouse entity) {
        materialWarehouseService.updateWarehouse(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "删除仓库")
@DeleteMapping("/{ids}")
@ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        materialWarehouseService.deleteWarehouses(ids);
        return ResponseResult.success();
    }
}
