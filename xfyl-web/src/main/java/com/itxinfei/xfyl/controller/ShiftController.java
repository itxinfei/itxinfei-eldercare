package com.itxinfei.xfyl.controller;

import com.itxinfei.xfyl.annotation.OperationLog;
import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.base.ResponseResult;
import com.itxinfei.xfyl.dto.ShiftSaveDto;
import com.itxinfei.xfyl.entity.ShiftSuggested;
import com.itxinfei.xfyl.service.ShiftService;
import com.itxinfei.xfyl.vo.ShiftVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

/**
 * 排班 Controller（14.5.100 / FR-3.24.01）。
 *
 * @author xfyl
 */
@RestController
@RequestMapping("/shift")
@Api(tags = "排班管理")
@Validated
public class ShiftController {

    @Resource
    private ShiftService shiftService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表")
    public ResponseResult<PageResponse<ShiftVo>> page(ShiftSuggested query,
                                                     @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                     @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(shiftService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情")
    public ResponseResult<ShiftVo> detail(@PathVariable Long id) {
        return ResponseResult.success(shiftService.detail(id));
    }

    @OperationLog(module = "员工人事", operation = "新增排班")
    @PostMapping
    @ApiOperation(value = "新增排班（草稿；同员工同日期冲突拒绝）")
    public ResponseResult<Long> save(@RequestBody ShiftSaveDto dto) {
        return ResponseResult.success("保存成功", shiftService.save(dto));
    }

    @OperationLog(module = "员工人事", operation = "修改排班")
    @PutMapping
    @ApiOperation(value = "修改排班（仅草稿可编辑）")
    public ResponseResult update(@RequestBody ShiftSaveDto dto) {
        shiftService.update(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "发布排班")
    @PutMapping("/{id}/publish")
    @ApiOperation(value = "发布排班（0→1）")
    public ResponseResult publish(@PathVariable Long id) {
        shiftService.publish(id);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "撤回排班")
    @PutMapping("/{id}/revoke")
    @ApiOperation(value = "撤回排班（1→2）")
    public ResponseResult revoke(@PathVariable Long id) {
        shiftService.revoke(id);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "删除排班")
    @DeleteMapping("/{ids}")
    @ApiOperation(value = "删除排班")
    public ResponseResult remove(@PathVariable Long[] ids) {
        shiftService.remove(ids);
        return ResponseResult.success();
    }
}
