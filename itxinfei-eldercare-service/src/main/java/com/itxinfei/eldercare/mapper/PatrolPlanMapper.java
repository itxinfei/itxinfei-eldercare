package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.PatrolPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 分级巡查计划 Mapper（14.5.123 / FR-3.30.06）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface PatrolPlanMapper {

    int insert(PatrolPlan entity);

    /** 唯一键（elder_id + shift_date + patrol_time）是否已存在：用于生成回执区分新增/幂等跳过 */
    int countByUk(@Param("elderId") Long elderId,
                  @Param("shiftDate") LocalDate shiftDate,
                  @Param("patrolTime") LocalDateTime patrolTime);

    PatrolPlan selectById(@Param("id") Long id);

    Page<PatrolPlan> selectPage(PatrolPlan query);

    /**
     * 在住老人清单（生成计划的来源：status 1启用 / 4入住中，口径待业务确认）。
     * 仅填 elderId / elderName / bedNumber 三个属性。
     */
    List<PatrolPlan> selectActiveElders();

    /**
     * 当天同班次已发布排班的第一个（取责任护理员快照 + 关联 shift_id，可空）。
     *
     * @return map：shift_id / staff_name；无则返回 null
     */
    Map<String, Object> selectDuty(@Param("shiftDate") LocalDate shiftDate,
                                   @Param("shiftCode") String shiftCode);

    /**
     * 待转逾期的计划：status='0' 且 patrol_time &lt; now（可选按班次日期过滤）。
     */
    List<PatrolPlan> selectPendingOverdue(@Param("shiftDate") LocalDate shiftDate,
                                          @Param("now") LocalDateTime now);

    /** 标记逾期：0 → 2（CAS） */
    int markOverdue(@Param("id") Long id);

    /** 执行：0/2 → 1（CAS，允许逾期补执行） */
    int markExecuted(@Param("id") Long id);

    /** 处理：2 → 3（CAS，值班长操作） */
    int markHandled(@Param("id") Long id);
}
