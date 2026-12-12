package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.MaterialCategory;
import com.itxinfei.eldercare.service.MaterialMasterService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 物资分类 Controller（FR-3.19.01 / 14.5.87）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/material-category")
@Api(tags = "物资分类")
@Validated
public class MaterialCategoryController {

    @Resource
    private MaterialMasterService materialMasterService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<MaterialCategory>> page(MaterialCategory query,
                                                               @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                               @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialMasterService.categoryPage(query, pageNum, pageSize));
    }

    @GetMapping("/list")
    @ApiOperation(value = "全部列表")
    public ResponseResult<List<MaterialCategory>> list(MaterialCategory query) {
        return ResponseResult.success(materialMasterService.categoryList(query));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<MaterialCategory> getInfo(@PathVariable Long id) {
        return ResponseResult.success(materialMasterService.getCategory(id));
    }

@OperationLog(module = "物资管理", operation = "新增分类")
@PostMapping
@ApiOperation(value = "新增")
    public ResponseResult add(@RequestBody MaterialCategory entity) {
        materialMasterService.addCategory(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "修改分类")
@PutMapping
@ApiOperation(value = "修改")
    public ResponseResult edit(@RequestBody MaterialCategory entity) {
        materialMasterService.updateCategory(entity);
        return ResponseResult.success();
    }

@OperationLog(module = "物资管理", operation = "删除分类")
@DeleteMapping("/{ids}")
@ApiOperation(value = "删除（逻辑删除）")
    public ResponseResult remove(@PathVariable Long[] ids) {
        materialMasterService.deleteCategories(ids);
        return ResponseResult.success();
    }
}
