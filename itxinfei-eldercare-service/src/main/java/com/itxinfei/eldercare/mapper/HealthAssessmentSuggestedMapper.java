package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.HealthAssessmentSuggested;
import com.itxinfei.eldercare.vo.HealthAssessmentVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 健康评估记录 Mapper（14.5 FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface HealthAssessmentSuggestedMapper {

    /** 条件分页（联查老人/评估人） */
    Page<HealthAssessmentVo> selectPage(HealthAssessmentSuggested query);

    /** 主键查询 */
    HealthAssessmentVo selectById(@Param("id") Long id);

    /** 按老人+日期+量表查重 */
    int countByElderDateScale(@Param("elderId") Long elderId,
                              @Param("assessmentDate") LocalDate assessmentDate,
                              @Param("scaleCode") String scaleCode,
                              @Param("excludeId") Long excludeId);

    /** 待办指标域：近 N 天已完成评估数 */
    int countRecentFinished(@Param("days") Integer days);

    int insert(HealthAssessmentSuggested entity);

    int update(HealthAssessmentSuggested entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
