package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.DishDto;
import com.itxinfei.eldercare.service.DishService;
import com.itxinfei.eldercare.vo.DishVo;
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
 * 菜品控制器。
 */
@Slf4j
@Api(tags = "餐饮管理-菜品")
@RestController
@Validated
@RequestMapping("/dish")
public class DishController {

    @Resource
    private DishService dishService;

    /**
     * 分页查询菜品。
     *
     * @param pageNum  页码
     * @param pageSize 每页数量
     * @param dishName 菜品名称（模糊）
     * @param category 分类
     * @return 分页结果
     */
    @ApiOperation(value = "分页查询菜品")
    @GetMapping("/page")
    public ResponseResult<PageResponse<DishVo>> page(@RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                                     @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
                                                     String dishName, String category) {
        return ResponseResult.success(dishService.page(pageNum, pageSize, dishName, category));
    }

    /**
     * 查询全部启用菜品（供套餐/点餐选择）。
     *
     * @return 菜品列表
     */
    @ApiOperation(value = "查询全部启用菜品")
    @GetMapping("/listAll")
    public ResponseResult<List<DishVo>> listAll() {
        return ResponseResult.success(dishService.listAllEnabled());
    }

    /**
     * 新增菜品。
     *
     * @param dishDto 菜品
     * @return 操作结果
     */
    @ApiOperation(value = "新增菜品")
    @PostMapping
    public ResponseResult insert(@Valid @RequestBody DishDto dishDto) {
        dishService.insert(dishDto);
        return ResponseResult.success();
    }

    /**
     * 修改菜品。
     *
     * @param id      主键
     * @param dishDto 菜品
     * @return 操作结果
     */
    @ApiOperation(value = "修改菜品")
    @PutMapping("/{id}")
    public ResponseResult update(@PathVariable("id") Long id, @Valid @RequestBody DishDto dishDto) {
        dishService.update(id, dishDto);
        return ResponseResult.success();
    }

    /**
     * 删除菜品。
     *
     * @param id 主键
     * @return 操作结果
     */
    @ApiOperation(value = "删除菜品")
    @DeleteMapping("/{id}")
    public ResponseResult delete(@PathVariable("id") Long id) {
        dishService.delete(id);
        return ResponseResult.success();
    }

    /**
     * 查询菜品详情。
     *
     * @param id 主键
     * @return 菜品
     */
    @ApiOperation(value = "查询菜品详情")
    @GetMapping("/{id}")
    public ResponseResult<DishVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(dishService.detail(id));
    }
}
