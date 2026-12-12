package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.MealExecuteRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 配餐执行记录 Mapper（14.5.125 / FR-3.30.10）。追加写，不改不删。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface MealExecuteRecordMapper {

    int insert(MealExecuteRecord entity);

    MealExecuteRecord selectById(@Param("id") Long id);

    Page<MealExecuteRecord> selectPage(MealExecuteRecord query);

    /** 计划下已有执行记录数（发布→执行中/完成判定用） */
    int countByPlanId(@Param("planId") Long planId);
}
