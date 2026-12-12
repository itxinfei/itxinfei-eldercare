package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.MealPlanItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 配餐计划明细 Mapper（14.5.125 / FR-3.30.10）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface MealPlanItemMapper {

    int insert(MealPlanItem entity);

    /** 逻辑删除某计划的全部明细（保存时全量覆盖用） */
    int deleteByPlanId(@Param("planId") Long planId,
                       @Param("operatorId") Long operatorId);

    List<MealPlanItem> selectByPlanId(@Param("planId") Long planId);
}
