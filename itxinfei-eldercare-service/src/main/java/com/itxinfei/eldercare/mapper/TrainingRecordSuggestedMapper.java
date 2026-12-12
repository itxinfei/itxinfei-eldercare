package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.TrainingRecordSuggested;
import com.itxinfei.eldercare.vo.TrainingRecordVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 培训记录 Mapper（14.5.101 / FR-3.24.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface TrainingRecordSuggestedMapper {

    Page<TrainingRecordVo> selectPage(TrainingRecordSuggested query);

    TrainingRecordVo selectById(@Param("id") Long id);

    int insert(TrainingRecordSuggested entity);

    int update(TrainingRecordSuggested entity);

    int deleteByIds(@Param("ids") Long[] ids);

    /** 同计划同员工查重 */
    TrainingRecordSuggested selectByPlanAndStaff(@Param("planId") Long planId,
                                                 @Param("staffId") Long staffId);
}
