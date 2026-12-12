package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.PatrolOverdue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 分级巡查逾期清单 Mapper（14.5.123 / FR-3.30.06）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface PatrolOverdueMapper {

    /** 插入（uk_plan 幂等：重复扫描不产生第二条） */
    int insertIgnore(PatrolOverdue entity);

    Page<PatrolOverdue> selectPage(PatrolOverdue query);

    PatrolOverdue selectById(@Param("id") Long id);

    /** 处理：0 → 1（CAS） */
    int handle(@Param("id") Long id,
               @Param("handleRemark") String handleRemark,
               @Param("operatorId") Long operatorId,
               @Param("operatorName") String operatorName);

    /** 补执行联动闭环：把该计划下 0待处理 的逾期置为 1已处理 */
    int closeByPlanId(@Param("planId") Long planId,
                      @Param("handleRemark") String handleRemark,
                      @Param("operatorId") Long operatorId,
                      @Param("operatorName") String operatorName);
}
