package com.itxinfei.eldercare.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.ElderAssessmentSaveDto;
import com.itxinfei.eldercare.entity.AssessmentReviewPlan;
import com.itxinfei.eldercare.entity.AssessmentVersion;
import com.itxinfei.eldercare.entity.ElderAssessment;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.ElderAssessmentService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.AssessmentDimensionConfigVo;
import com.itxinfei.eldercare.vo.AssessmentReviewPlanVo;
import com.itxinfei.eldercare.vo.ElderAssessmentDetailVo;
import com.itxinfei.eldercare.vo.ElderAssessmentVo;
import com.itxinfei.eldercare.vo.UserVo;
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
import java.util.List;

/**
 * 能力评估控制器（管理端，14.5 FR-3.30.01 / FR-3.30.02）。
 * <p>
 * 维度清单/分值域/复评周期来自运营配置中心；历史版本只读，修改走新建版本。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "能力评估")
@RestController
@Validated
@RequestMapping("/assessment")
public class ElderAssessmentController {

    @Resource
    private ElderAssessmentService assessmentService;

    /**
     * 评估台账分页。
     */
    @ApiOperation(value = "评估分页")
    @GetMapping("/page")
    public ResponseResult<PageResponse<ElderAssessmentVo>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            String keyword, String assessmentType, String status, String startDate, String endDate) {
        ElderAssessment query = new ElderAssessment();
        query.setKeyword(keyword);
        query.setAssessmentType(assessmentType);
        query.setStatus(status);
        query.setStartDate(startDate);
        query.setEndDate(endDate);
        return ResponseResult.success(assessmentService.page(query, pageNum, pageSize));
    }

    /**
     * 评估详情（含维度取值与版本快照）。
     */
    @ApiOperation(value = "评估详情")
    @GetMapping("/{id}")
    public ResponseResult<ElderAssessmentDetailVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(assessmentService.detail(id));
    }

    /**
     * 版本快照列表（只读）。
     */
    @ApiOperation(value = "版本快照")
    @GetMapping("/version/list")
    public ResponseResult<List<AssessmentVersion>> versions(@RequestParam("assessmentId") Long assessmentId) {
        return ResponseResult.success(assessmentService.versions(assessmentId));
    }

    /**
     * 维度配置（前端渲染用）。
     */
    @ApiOperation(value = "维度配置")
    @GetMapping("/dimension-config")
    public ResponseResult<List<AssessmentDimensionConfigVo>> dimensionConfig() {
        return ResponseResult.success(assessmentService.dimensionConfig());
    }

    /**
     * 保存草稿（新增）。
     */
    @ApiOperation(value = "保存草稿")
    @OperationLog(module = "能力评估", operation = "保存草稿")
    @PostMapping("/save")
    public ResponseResult<Long> save(@RequestBody ElderAssessmentSaveDto dto) {
        return ResponseResult.success(assessmentService.save(dto, operatorId(), operatorName()));
    }

    /**
     * 修改草稿（仅草稿态）。
     */
    @ApiOperation(value = "修改草稿")
    @OperationLog(module = "能力评估", operation = "修改草稿")
    @PutMapping("/update")
    public ResponseResult<Void> update(@RequestBody ElderAssessmentSaveDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("评估ID不能为空");
        }
        assessmentService.update(dto.getId(), dto, operatorId(), operatorName());
        return ResponseResult.success();
    }

    /**
     * 提交（校验必填维度齐全 + 分值域 + 总分，生成版本快照）。
     */
    @ApiOperation(value = "提交评估")
    @OperationLog(module = "能力评估", operation = "提交评估")
    @PostMapping("/submit/{id}")
    public ResponseResult<Void> submit(@PathVariable("id") Long id) {
        assessmentService.submit(id, operatorId(), operatorName());
        return ResponseResult.success();
    }

    /**
     * 确认（生成复评计划）。
     */
    @ApiOperation(value = "确认评估")
    @OperationLog(module = "能力评估", operation = "确认评估")
    @PostMapping("/confirm/{id}")
    public ResponseResult<Void> confirm(@PathVariable("id") Long id) {
        assessmentService.confirm(id, operatorId(), operatorName());
        return ResponseResult.success();
    }

    /**
     * 逻辑删除（仅草稿态）。
     */
    @ApiOperation(value = "删除评估")
    @OperationLog(module = "能力评估", operation = "删除评估")
    @DeleteMapping("/{id}")
    public ResponseResult<Void> remove(@PathVariable("id") Long id) {
        assessmentService.remove(id);
        return ResponseResult.success();
    }

    /**
     * 复评计划分页（逾期实时计算）。
     */
    @ApiOperation(value = "复评计划分页")
    @GetMapping("/review/page")
    public ResponseResult<PageResponse<AssessmentReviewPlanVo>> reviewPage(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            String keyword, String status, String overdueOnly, String startDate, String endDate) {
        AssessmentReviewPlan query = new AssessmentReviewPlan();
        query.setKeyword(keyword);
        query.setStatus(status);
        query.setOverdueOnly(overdueOnly);
        query.setStartDate(startDate);
        query.setEndDate(endDate);
        return ResponseResult.success(assessmentService.reviewPage(query, pageNum, pageSize));
    }

    /**
     * 完成复评。
     */
    @ApiOperation(value = "完成复评")
    @OperationLog(module = "能力评估", operation = "完成复评")
    @PostMapping("/review/finish/{id}")
    public ResponseResult<Void> reviewFinish(@PathVariable("id") Long id) {
        assessmentService.reviewFinish(id, operatorId());
        return ResponseResult.success();
    }

    /**
     * 取消复评计划（留痕，原因必填）。
     */
    @ApiOperation(value = "取消复评计划")
    @OperationLog(module = "能力评估", operation = "取消复评计划")
    @PostMapping("/review/cancel/{id}")
    public ResponseResult<Void> reviewCancel(@PathVariable("id") Long id,
                                             @RequestParam(value = "remark", required = false) String remark) {
        assessmentService.reviewCancel(id, remark, operatorId());
        return ResponseResult.success();
    }

    private Long operatorId() {
        Long id = UserThreadLocal.getMgtUserId();
        if (id == null) {
            throw new BaseException("未获取到操作人信息，请重新登录");
        }
        return id;
    }

    private String operatorName() {
        String subject = UserThreadLocal.getSubject();
        if (StrUtil.isBlank(subject)) {
            return null;
        }
        try {
            UserVo user = JSONUtil.toBean(subject, UserVo.class);
            if (user == null) {
                return null;
            }
            return StrUtil.isNotBlank(user.getNickName()) ? user.getNickName() : user.getRealName();
        } catch (Exception e) {
            log.warn("解析当前用户姓名失败", e);
            return null;
        }
    }
}
