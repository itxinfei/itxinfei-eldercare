package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.LeadFollowUpDto;
import com.itxinfei.eldercare.dto.LeadSaveDto;
import com.itxinfei.eldercare.dto.LeadStageDto;
import com.itxinfei.eldercare.dto.LeadTagsDto;
import com.itxinfei.eldercare.entity.LeadSuggested;
import com.itxinfei.eldercare.service.LeadService;
import com.itxinfei.eldercare.vo.LeadDetailVo;
import com.itxinfei.eldercare.vo.LeadFunnelVo;
import com.itxinfei.eldercare.vo.LeadItemVo;
import com.itxinfei.eldercare.vo.LeadOptionsVo;
import com.itxinfei.eldercare.vo.LeadSaveVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 意向客户 Controller（14.5.96 / FR-3.23.01）。
 * <p>
 * 权限：GET /lead/** 查询（含详情明文手机号）；POST/PUT /lead/** 写操作。
 * 导出走操作日志留痕（口径建议值待 Q-188）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/lead")
@Api(tags = "意向客户")
@Validated
public class LeadController {

    @Resource
    private LeadService leadService;

    @PostMapping
    @ApiOperation(value = "登记咨询（线索+首条咨询+标签，单事务）")
    public ResponseResult<LeadSaveVo> save(@RequestBody LeadSaveDto dto) {
        return ResponseResult.success(leadService.save(dto));
    }

    @OperationLog(module = "营销获客", operation = "线索跟进")
    @PostMapping("/{id}/followUp")
    @ApiOperation(value = "跟进（新线索首次跟进自动推进到已联系）")
    public ResponseResult followUp(@PathVariable Long id, @RequestBody LeadFollowUpDto dto) {
        leadService.followUp(id, dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "营销获客", operation = "线索打标签")
    @PutMapping("/{id}/tags")
    @ApiOperation(value = "标签全量覆盖")
    public ResponseResult updateTags(@PathVariable Long id, @RequestBody LeadTagsDto dto) {
        leadService.updateTags(id, dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "营销获客", operation = "线索阶段变更")
    @PutMapping("/{id}/stage")
    @ApiOperation(value = "阶段变更（非法迁移返回「阶段状态非法」）")
    public ResponseResult changeStage(@PathVariable Long id, @RequestBody LeadStageDto dto) {
        leadService.changeStage(id, dto);
        return ResponseResult.success();
    }

    @GetMapping("/page")
    @ApiOperation(value = "分页列表（手机号脱敏）")
    public ResponseResult<PageResponse<LeadItemVo>> page(LeadSuggested query,
                                                         @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                         @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(leadService.page(query, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @ApiOperation(value = "详情（手机号明文，含咨询/跟进记录）")
    public ResponseResult<LeadDetailVo> getInfo(@PathVariable Long id) {
        return ResponseResult.success(leadService.detail(id));
    }

    @GetMapping("/funnel")
    @ApiOperation(value = "漏斗统计（阶段计数与相邻转化率）")
    public ResponseResult<LeadFunnelVo> funnel() {
        return ResponseResult.success(leadService.funnel());
    }

    @GetMapping("/options")
    @ApiOperation(value = "字典选项（来源/标签，来自规则配置）")
    public ResponseResult<LeadOptionsVo> options() {
        return ResponseResult.success(leadService.options());
    }

    @GetMapping("/bookable")
    @ApiOperation(value = "可预定线索（阶段=意向/到访，供床位预定下拉）")
    public ResponseResult<List<LeadItemVo>> bookable() {
        return ResponseResult.success(leadService.listBookable());
    }

    @OperationLog(module = "营销获客", operation = "导出发索")
    @GetMapping("/export")
    @ApiOperation(value = "导出线索数据（JSON，手机号脱敏；由前端生成 CSV，操作留痕）")
    public ResponseResult<List<LeadItemVo>> export(LeadSuggested query) {
        return ResponseResult.success(leadService.exportList(query));
    }
}
