package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.PerformanceSaveDto;
import com.itxinfei.eldercare.entity.PerformanceSuggested;
import com.itxinfei.eldercare.vo.PerformanceVo;

import java.util.Map;

/**
 * 绩效 Service（14.5.101 / FR-3.24.02）。
 *
 * @author itxinfei-eldercare
 */
public interface PerformanceService {

    PageResponse<PerformanceVo> page(PerformanceSuggested query, Integer pageNum, Integer pageSize);

    PerformanceVo detail(Long id);

    /** 提交评分（按 hr.performance.weights 加权计算总分与评级，草稿） */
    Long save(PerformanceSaveDto dto);

    /** 修改评分（仅草稿可改） */
    void update(PerformanceSaveDto dto);

    /** 确认评分（CAS 0→1） */
    void confirm(Long id);

    /** 当前权重与评级阈值（供前端展示，配置优先、代码兜底） */
    Map<String, Object> rules();
}
