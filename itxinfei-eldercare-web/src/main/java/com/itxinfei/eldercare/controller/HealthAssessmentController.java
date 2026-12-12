package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.HealthAssessmentSaveDto;
import com.itxinfei.eldercare.entity.HealthAssessmentSuggested;
import com.itxinfei.eldercare.service.HealthAssessmentService;
import com.itxinfei.eldercare.vo.HealthAssessmentVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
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
 * 健康评估记录控制器（管理端，14.5 FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "健康评估")
@RestController
@Validated
@RequestMapping("/health-assessment")
public class HealthAssessmentController {

    @Resource
    private HealthAssessmentService healthAssessmentService;

    /**
     * 评估记录分页。
     */
    @ApiOperation(value = "评估记录分页")
    @GetMapping("/page")
    public ResponseResult<PageResponse<HealthAssessmentVo>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            String keyword, String assessmentStatus, String startDate, String endDate) {
        HealthAssessmentSuggested query = new HealthAssessmentSuggested();
        query.setKeyword(keyword);
        query.setAssessmentStatus(assessmentStatus);
        query.setStartDate(parseDate(startDate));
        query.setEndDate(parseDate(endDate));
        return ResponseResult.success(healthAssessmentService.page(query, pageNum, pageSize));
    }

    /**
     * 新增评估记录。
     */
    @ApiOperation(value = "新增评估记录")
    @OperationLog(module = "健康报告", operation = "新增评估记录")
    @PostMapping
    public ResponseResult<Long> insert(@Valid @RequestBody HealthAssessmentSaveDto dto) {
        dto.setId(null);
        return ResponseResult.success(healthAssessmentService.save(dto));
    }

    /**
     * 修改评估记录。
     */
    @ApiOperation(value = "修改评估记录")
    @OperationLog(module = "健康报告", operation = "修改评估记录")
    @PutMapping("/{id}")
    public ResponseResult<Void> update(@PathVariable("id") Long id, @Valid @RequestBody HealthAssessmentSaveDto dto) {
        dto.setId(id);
        healthAssessmentService.save(dto);
        return ResponseResult.success();
    }

    /**
     * 删除评估记录（接口资源仅登记 PUT/health-assessment/**，故用 PUT）。
     */
    @ApiOperation(value = "删除评估记录")
    @OperationLog(module = "健康报告", operation = "删除评估记录")
    @PutMapping("/remove")
    public ResponseResult<Void> remove(@RequestParam("ids") Long[] ids) {
        healthAssessmentService.remove(ids);
        return ResponseResult.success();
    }

    /**
     * 评估记录详情。
     */
    @ApiOperation(value = "评估记录详情")
    @GetMapping("/{id}")
    public ResponseResult<HealthAssessmentVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(healthAssessmentService.detail(id));
    }

    private java.time.LocalDate parseDate(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return java.time.LocalDate.parse(text.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
