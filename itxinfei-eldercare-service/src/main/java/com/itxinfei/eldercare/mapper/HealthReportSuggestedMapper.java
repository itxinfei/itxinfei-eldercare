package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.HealthReportSuggested;
import com.itxinfei.eldercare.vo.HealthReportVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * AI 健康报告 Mapper（14.5 FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface HealthReportSuggestedMapper {

    /** 条件分页（联查评估/老人/医生） */
    Page<HealthReportVo> selectPage(HealthReportSuggested query);

    /** 主键查询 */
    HealthReportVo selectById(@Param("id") Long id);

    /** 按评估+模板查询既有报告（幂等键） */
    HealthReportVo selectByAssessmentAndTemplate(@Param("assessmentId") Long assessmentId,
                                                 @Param("templateId") String templateId);

    int insert(HealthReportSuggested entity);

    int update(HealthReportSuggested entity);

    /** 医生签署：仅允许待复核→已签署（CAS） */
    int sign(@Param("id") Long id, @Param("doctorId") Long doctorId);

    int deleteByIds(@Param("ids") Long[] ids);
}
