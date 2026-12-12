package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.Location;
import com.itxinfei.eldercare.service.MaterialWarehouseService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 库位 Controller（FR-3.19.02 / 14.5.88）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/location")
@Api(tags = "库位")
@Validated
public class LocationController {

    @Resource
    private MaterialWarehouseService materialWarehouseService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<Location>> page(Location query,
                                                        @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                        @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialWarehouseService.locationPage(query, pageNum, pageSize));
    }

    @GetMapping("/list")
    @ApiOperation(value = "全部列表")
    public ResponseResult<List<Location>> list(Location query) {
        return ResponseResult.success(materialWarehouseService.locationList(query));
    }

    @GetMapping("/enabled-list")
    @ApiOperation(value = "启用列表（供出入库下拉）")
    public ResponseResult<List<Location>> enabledList() {
        return ResponseResult.success(materialWarehouseService.locationEnabledList());
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<Location> getInfo(@PathVariable Long id) {
        return ResponseResult.success(materialWarehouseService.getLocation(id));
    }

@OperationLog(module = "物资管理", operation = "新增库位")
@PostMapping
@ApiOperation(value = "新增")
    public ResponseResult add(@RequestBody Location entity) {
        materialWarehouseService.addLocation(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "修改库位")
@PutMapping
@ApiOperation(value = "修改")
    public ResponseResult edit(@RequestBody Location entity) {
        materialWarehouseService.updateLocation(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "删除库位")
@DeleteMapping("/{ids}")
@ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        materialWarehouseService.deleteLocations(ids);
        return ResponseResult.success();
    }
}
