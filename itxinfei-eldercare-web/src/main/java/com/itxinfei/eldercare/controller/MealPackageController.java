package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.MealPackageDto;
import com.itxinfei.eldercare.service.MealPackageService;
import com.itxinfei.eldercare.vo.MealPackageVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

/**
 * 餐饮套餐控制器。
 */
@Slf4j
@Api(tags = "餐饮管理-套餐")
@RestController
@Validated
@RequestMapping("/mealPackage")
public class MealPackageController {

    @Resource
    private MealPackageService mealPackageService;

    /**
     * 分页查询套餐。
     *
     * @param pageNum     页码
     * @param pageSize    每页数量
     * @param packageName 套餐名称（模糊）
     * @return 分页结果
     */
    @ApiOperation(value = "分页查询套餐")
    @GetMapping("/page")
    public ResponseResult<PageResponse<MealPackageVo>> page(@RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                                            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
                                                            String packageName) {
        return ResponseResult.success(mealPackageService.page(pageNum, pageSize, packageName));
    }

    /**
     * 查询全部启用套餐（供点餐选择）。
     *
     * @return 套餐列表
     */
    @ApiOperation(value = "查询全部启用套餐")
    @GetMapping("/listAll")
    public ResponseResult<List<MealPackageVo>> listAll() {
        return ResponseResult.success(mealPackageService.listAllEnabled());
    }

    /**
     * 新增套餐。
     *
     * @param mealPackageDto 套餐
     * @return 操作结果
     */
    @ApiOperation(value = "新增套餐")
    @PostMapping
    public ResponseResult insert(@Valid @RequestBody MealPackageDto mealPackageDto) {
        mealPackageService.insert(mealPackageDto);
        return ResponseResult.success();
    }

    /**
     * 修改套餐。
     *
     * @param id             主键
     * @param mealPackageDto 套餐
     * @return 操作结果
     */
    @ApiOperation(value = "修改套餐")
    @PutMapping("/{id}")
    public ResponseResult update(@PathVariable("id") Long id, @Valid @RequestBody MealPackageDto mealPackageDto) {
        mealPackageService.update(id, mealPackageDto);
        return ResponseResult.success();
    }

    /**
     * 删除套餐。
     *
     * @param id 主键
     * @return 操作结果
     */
    @ApiOperation(value = "删除套餐")
    @DeleteMapping("/{id}")
    public ResponseResult delete(@PathVariable("id") Long id) {
        mealPackageService.delete(id);
        return ResponseResult.success();
    }

    /**
     * 查询套餐详情。
     *
     * @param id 主键
     * @return 套餐
     */
    @ApiOperation(value = "查询套餐详情")
    @GetMapping("/{id}")
    public ResponseResult<MealPackageVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(mealPackageService.detail(id));
    }
}
