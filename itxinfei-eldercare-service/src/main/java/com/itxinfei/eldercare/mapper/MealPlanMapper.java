package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.MealPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 周配餐计划 Mapper（14.5.125 / FR-3.30.10）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface MealPlanMapper {

    int insert(MealPlan entity);

    /** q1_a 幂等前置判定：同周 + 同等级 + 同类别已存在则跳过 */
    int countByUk(@Param("weekStart") LocalDate weekStart,
                  @Param("levelName") String levelName,
                  @Param("mealType") String mealType);

    MealPlan selectById(@Param("id") Long id);

    Page<MealPlan> selectPage(MealPlan query);

    /** 在住老人当前有效等级（FR-3.30.03 评估结论，去重） */
    List<String> selectActiveLevels();

    /** 发布：status 0→1（CAS） */
    int publish(@Param("id") Long id,
                @Param("operatorId") Long operatorId,
                @Param("operatorName") String operatorName);

    /** 状态回填：finish / abnormal */
    int updateStatus(@Param("id") Long id,
                     @Param("status") String status);
}
