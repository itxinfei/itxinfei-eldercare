package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.AccountabilityDto;
import com.itxinfei.eldercare.dto.IncidentNodeDto;
import com.itxinfei.eldercare.dto.IncidentSaveDto;
import com.itxinfei.eldercare.dto.RectificationDto;
import com.itxinfei.eldercare.entity.IncidentSuggested;
import com.itxinfei.eldercare.service.IncidentService;
import com.itxinfei.eldercare.vo.IncidentDetailVo;
import com.itxinfei.eldercare.vo.IncidentVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

/**
 * 事故管理 Controller（14.5.98 / FR-3.25.01 + 14.5.99 / FR-3.25.02）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/incident")
@Api(tags = "事故管理")
@Validated
public class IncidentController {

    @Resource
    private IncidentService incidentService;

    @GetMapping("/page")
    @ApiOperation(value = "事故分页列表")
    public ResponseResult<PageResponse<IncidentVo>> page(IncidentSuggested query,
                                                        @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                        @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(incidentService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "事故详情（含处理留痕/责任认定/整改措施）")
    public ResponseResult<IncidentDetailVo> detail(@PathVariable Long id) {
        return ResponseResult.success(incidentService.detail(id));
    }

    @OperationLog(module = "事故管理", operation = "登记事故")
    @PostMapping
    @ApiOperation(value = "登记事故")
    public ResponseResult<Long> save(@RequestBody IncidentSaveDto dto) {
        return ResponseResult.success("保存成功", incidentService.save(dto));
    }

    @OperationLog(module = "事故管理", operation = "修改事故信息")
    @PutMapping
    @ApiOperation(value = "修改事故基础信息（仅已登记状态）")
    public ResponseResult update(@RequestBody IncidentSaveDto dto) {
        incidentService.update(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "事故管理", operation = "删除事故")
    @DeleteMapping("/{ids}")
    @ApiOperation(value = "删除事故及关联记录")
    public ResponseResult remove(@PathVariable Long[] ids) {
        incidentService.remove(ids);
        return ResponseResult.success();
    }

    @OperationLog(module = "事故管理", operation = "事故上报")
    @PostMapping("/{id}/report")
    @ApiOperation(value = "上报（已登记→已上报）")
    public ResponseResult report(@PathVariable Long id, @RequestBody(required = false) IncidentNodeDto dto) {
        incidentService.report(id, dto == null ? null : dto.getOpinion());
        return ResponseResult.success();
    }

    @OperationLog(module = "事故管理", operation = "事故处置")
    @PostMapping("/{id}/handle")
    @ApiOperation(value = "处置（已上报→处置中）")
    public ResponseResult handle(@PathVariable Long id, @RequestBody(required = false) IncidentNodeDto dto) {
        incidentService.handle(id, dto == null ? null : dto.getOpinion());
        return ResponseResult.success();
    }

    @OperationLog(module = "事故管理", operation = "事故复核")
    @PostMapping("/{id}/review")
    @ApiOperation(value = "复核（处置中→待结案）")
    public ResponseResult review(@PathVariable Long id, @RequestBody(required = false) IncidentNodeDto dto) {
        incidentService.review(id, dto == null ? null : dto.getOpinion());
        return ResponseResult.success();
    }

    @OperationLog(module = "事故管理", operation = "事故结案")
    @PostMapping("/{id}/close")
    @ApiOperation(value = "结案（待结案→已结案）")
    public ResponseResult close(@PathVariable Long id, @RequestBody(required = false) IncidentNodeDto dto) {
        incidentService.close(id, dto == null ? null : dto.getOpinion());
        return ResponseResult.success();
    }

    @OperationLog(module = "事故管理", operation = "责任认定")
    @PostMapping("/accountability")
    @ApiOperation(value = "责任认定（仅已结案事故）")
    public ResponseResult<Long> accountability(@RequestBody AccountabilityDto dto) {
        return ResponseResult.success("操作成功", incidentService.accountability(dto));
    }

    @OperationLog(module = "事故管理", operation = "登记整改措施")
    @PostMapping("/rectification")
    @ApiOperation(value = "登记整改措施")
    public ResponseResult<Long> addRectification(@RequestBody RectificationDto dto) {
        return ResponseResult.success("保存成功", incidentService.addRectification(dto));
    }

    @OperationLog(module = "事故管理", operation = "更新整改措施")
    @PutMapping("/rectification")
    @ApiOperation(value = "更新整改措施/状态")
    public ResponseResult updateRectification(@RequestBody RectificationDto dto) {
        incidentService.updateRectification(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "事故管理", operation = "闭环确认")
    @PutMapping("/{id}/closeLoop")
    @ApiOperation(value = "闭环确认（须无未完成整改）")
    public ResponseResult closeLoop(@PathVariable Long id) {
        incidentService.closeLoop(id);
        return ResponseResult.success();
    }
}
