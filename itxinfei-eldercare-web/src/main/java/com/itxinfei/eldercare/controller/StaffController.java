package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.StaffSaveDto;
import com.itxinfei.eldercare.entity.StaffSuggested;
import com.itxinfei.eldercare.service.StaffService;
import com.itxinfei.eldercare.vo.StaffVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

import java.util.List;

/**
 * 员工档案 Controller（14.5.100 / FR-3.24.01）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/staff")
@Api(tags = "员工档案")
@Validated
public class StaffController {

    @Resource
    private StaffService staffService;

    @GetMapping("/page")
    @ApiOperation(value = "分页列表（手机号/证件脱敏）")
    public ResponseResult<PageResponse<StaffVo>> page(StaffSuggested query,
                                                     @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                     @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(staffService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情（明文）")
    public ResponseResult<StaffVo> detail(@PathVariable Long id) {
        return ResponseResult.success(staffService.detail(id));
    }

    @GetMapping("/list")
    @ApiOperation(value = "员工下拉列表")
    public ResponseResult<List<StaffVo>> list(StaffSuggested query) {
        return ResponseResult.success(staffService.list(query));
    }

    @OperationLog(module = "员工人事", operation = "新建员工档案")
    @PostMapping
    @ApiOperation(value = "新建员工档案")
    public ResponseResult<Long> save(@RequestBody StaffSaveDto dto) {
        return ResponseResult.success("保存成功", staffService.save(dto));
    }

    @OperationLog(module = "员工人事", operation = "修改员工档案")
    @PutMapping
    @ApiOperation(value = "修改员工档案")
    public ResponseResult update(@RequestBody StaffSaveDto dto) {
        staffService.update(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "删除员工档案")
    @DeleteMapping("/{ids}")
    @ApiOperation(value = "删除员工档案")
    public ResponseResult remove(@PathVariable Long[] ids) {
        staffService.remove(ids);
        return ResponseResult.success();
    }
}
