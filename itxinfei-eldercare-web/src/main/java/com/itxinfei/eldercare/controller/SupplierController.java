package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.Supplier;
import com.itxinfei.eldercare.service.MaterialMasterService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 供应商 Controller（FR-3.19.01 / 14.5.87）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/supplier")
@Api(tags = "供应商")
@Validated
public class SupplierController {

    @Resource
    private MaterialMasterService materialMasterService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<Supplier>> page(Supplier query,
                                                       @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                       @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialMasterService.supplierPage(query, pageNum, pageSize));
    }

    @GetMapping("/list")
    @ApiOperation(value = "全部列表")
    public ResponseResult<List<Supplier>> list(Supplier query) {
        return ResponseResult.success(materialMasterService.supplierList(query));
    }

    @GetMapping("/enabled-list")
    @ApiOperation(value = "启用列表（供物资绑定下拉）")
    public ResponseResult<List<Supplier>> enabledList() {
        return ResponseResult.success(materialMasterService.supplierEnabledList());
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<Supplier> getInfo(@PathVariable Long id) {
        return ResponseResult.success(materialMasterService.getSupplier(id));
    }

@OperationLog(module = "物资管理", operation = "新增供应商")
@PostMapping
@ApiOperation(value = "新增")
    public ResponseResult add(@RequestBody Supplier entity) {
        materialMasterService.addSupplier(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "修改供应商")
@PutMapping
@ApiOperation(value = "修改")
    public ResponseResult edit(@RequestBody Supplier entity) {
        materialMasterService.updateSupplier(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "删除供应商")
@DeleteMapping("/{ids}")
@ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        materialMasterService.deleteSuppliers(ids);
        return ResponseResult.success();
    }
}
