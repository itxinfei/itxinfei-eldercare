package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.DiningOrderDto;
import com.itxinfei.eldercare.service.DiningOrderService;
import com.itxinfei.eldercare.vo.DiningOrderVo;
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

/**
 * 点餐记录控制器。
 */
@Slf4j
@Api(tags = "餐饮管理-点餐")
@RestController
@Validated
@RequestMapping("/diningOrder")
public class DiningOrderController {

    @Resource
    private DiningOrderService diningOrderService;

    /**
     * 分页查询点餐记录。
     *
     * @param pageNum   页码
     * @param pageSize  每页数量
     * @param elderName 老人姓名（模糊）
     * @param mealTime  餐次
     * @param status    状态
     * @return 分页结果
     */
    @ApiOperation(value = "分页查询点餐记录")
    @GetMapping("/page")
    public ResponseResult<PageResponse<DiningOrderVo>> page(@RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                                            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
                                                            String elderName, String mealTime, Integer status) {
        return ResponseResult.success(diningOrderService.page(pageNum, pageSize, elderName, mealTime, status));
    }

    /**
     * 新增点餐记录。
     *
     * @param diningOrderDto 点餐记录
     * @return 操作结果
     */
    @ApiOperation(value = "新增点餐记录")
    @PostMapping
    public ResponseResult insert(@Valid @RequestBody DiningOrderDto diningOrderDto) {
        diningOrderService.insert(diningOrderDto);
        return ResponseResult.success();
    }

    /**
     * 更新点餐状态。
     *
     * @param id     主键
     * @param status 目标状态
     * @return 操作结果
     */
    @ApiOperation(value = "更新点餐状态")
    @PutMapping("/{id}/status/{status}")
    public ResponseResult updateStatus(@PathVariable("id") Long id, @PathVariable("status") Integer status) {
        diningOrderService.updateStatus(id, status);
        return ResponseResult.success();
    }

    /**
     * 删除点餐记录。
     *
     * @param id 主键
     * @return 操作结果
     */
    @ApiOperation(value = "删除点餐记录")
    @DeleteMapping("/{id}")
    public ResponseResult delete(@PathVariable("id") Long id) {
        diningOrderService.delete(id);
        return ResponseResult.success();
    }

    /**
     * 查询点餐记录详情。
     *
     * @param id 主键
     * @return 点餐记录
     */
    @ApiOperation(value = "查询点餐记录详情")
    @GetMapping("/{id}")
    public ResponseResult<DiningOrderVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(diningOrderService.detail(id));
    }
}
