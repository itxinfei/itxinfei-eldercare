package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.PerformanceSuggested;
import com.itxinfei.eldercare.vo.PerformanceVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 绩效 Mapper（14.5.101 / FR-3.24.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface PerformanceSuggestedMapper {

    /** 条件分页（联查员工姓名） */
    Page<PerformanceVo> selectPage(PerformanceSuggested query);

    /** 主键查询 */
    PerformanceVo selectById(@Param("id") Long id);

    int insert(PerformanceSuggested entity);

    int update(PerformanceSuggested entity);

    /** 同员工同周期查重 */
    PerformanceSuggested selectByStaffAndPeriod(@Param("staffId") Long staffId,
                                                @Param("period") String period);

    /** 确认评分（CAS：0→1，写确认时间） */
    int confirm(@Param("id") Long id);
}
