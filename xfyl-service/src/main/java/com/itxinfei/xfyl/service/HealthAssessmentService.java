package com.itxinfei.xfyl.service;

import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.dto.HealthAssessmentSaveDto;
import com.itxinfei.xfyl.entity.HealthAssessmentSuggested;
import com.itxinfei.xfyl.vo.HealthAssessmentVo;

/**
 * 健康评估记录服务（14.5 FR-3.26.02：AI 健康报告的上游输入）。
 *
 * @author xfyl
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
