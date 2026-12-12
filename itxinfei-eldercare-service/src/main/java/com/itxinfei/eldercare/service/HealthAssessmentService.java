package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.HealthAssessmentSaveDto;
import com.itxinfei.eldercare.entity.HealthAssessmentSuggested;
import com.itxinfei.eldercare.vo.HealthAssessmentVo;

/**
 * 健康评估记录服务（14.5 FR-3.26.02：AI 健康报告的上游输入）。
 *
 * @author itxinfei-eldercare
 */
public interface HealthAssessmentService {

    /** 条件分页（关键字/状态/日期区间） */
    PageResponse<HealthAssessmentVo> page(HealthAssessmentSuggested query, Integer pageNum, Integer pageSize);

    /** 新增/编辑（含老人+日期+量表查重） */
    Long save(HealthAssessmentSaveDto dto);

    /** 详情 */
    HealthAssessmentVo detail(Long id);

    /** 删除 */
    void remove(Long[] ids);
}
