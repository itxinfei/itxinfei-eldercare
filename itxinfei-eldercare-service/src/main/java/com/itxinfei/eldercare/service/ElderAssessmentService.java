package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ElderAssessmentSaveDto;
import com.itxinfei.eldercare.entity.AssessmentReviewPlan;
import com.itxinfei.eldercare.entity.AssessmentVersion;
import com.itxinfei.eldercare.entity.ElderAssessment;
import com.itxinfei.eldercare.vo.AssessmentDimensionConfigVo;
import com.itxinfei.eldercare.vo.AssessmentReviewPlanVo;
import com.itxinfei.eldercare.vo.ElderAssessmentDetailVo;
import com.itxinfei.eldercare.vo.ElderAssessmentVo;

import java.util.List;

/**
 * 能力评估服务（14.5 FR-3.30.01 / FR-3.30.02）。
 *
 * @author itxinfei-eldercare
 */
public interface ElderAssessmentService {

    PageResponse<ElderAssessmentVo> page(ElderAssessment query, Integer pageNum, Integer pageSize);

    ElderAssessmentDetailVo detail(Long id);

    List<AssessmentVersion> versions(Long assessmentId);

    /**
     * 维度配置（字典清单 + 分值域 + 国标预留），供前端渲染。
     */
    List<AssessmentDimensionConfigVo> dimensionConfig();

    Long save(ElderAssessmentSaveDto dto, Long operatorId, String operatorName);

    void update(Long id, ElderAssessmentSaveDto dto, Long operatorId, String operatorName);

    /**
     * 提交：校验必填维度齐全 + 分值域 + 总分，写入等级并生成版本快照（仅草稿态可提交）。
     */
    void submit(Long id, Long operatorId, String operatorName);

    /**
     * 确认：按配置周期生成复评计划（仅已提交可确认）。
     */
    void confirm(Long id, Long operatorId, String operatorName);

    void remove(Long id);

    PageResponse<AssessmentReviewPlanVo> reviewPage(AssessmentReviewPlan query, Integer pageNum, Integer pageSize);

    void reviewFinish(Long id, Long operatorId);

    /**
     * 取消复评计划（留痕，备注必填）。
     */
    void reviewCancel(Long id, String remark, Long operatorId);

    /**
     * 退住流程调用：出院时确保存在出院评估小结（当天幂等；自动生成不阻塞退住）。
     */
    void ensureDischargeSummary(Long elderId, Long operatorId, String operatorName);

    /**
     * 调度兜底：扫描到期未复评的计划置逾期标记。
     */
    int scanOverdue();
}
