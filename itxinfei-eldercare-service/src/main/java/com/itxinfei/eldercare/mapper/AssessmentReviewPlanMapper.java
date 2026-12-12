package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.AssessmentReviewPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 复评计划 Mapper（14.5 FR-3.30.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface AssessmentReviewPlanMapper {

    int insert(AssessmentReviewPlan entity);

    AssessmentReviewPlan selectById(Long id);

    /**
     * 分页查询；逾期标记按 due_date 实时计算（不依赖调度落库）。
     */
    Page<AssessmentReviewPlan> selectPage(AssessmentReviewPlan query);

    /**
     * 完成复评：status 0 -> 1，回写完成时间。
     */
    int finish(@Param("id") Long id, @Param("operatorId") Long operatorId);

    /**
     * 取消计划（留痕）：status 0 -> 2。
     */
    int cancel(@Param("id") Long id, @Param("remark") String remark,
               @Param("operatorId") Long operatorId);

    /**
     * 调度兜底：把到期未复评的计划置逾期标记。
     */
    int scanOverdue();

    /**
     * 是否存在同老人同应复评日的有效计划（防重用）。
     */
    int countActiveByElderAndDueDate(@Param("elderId") Long elderId,
                                     @Param("dueDate") String dueDate);
}
