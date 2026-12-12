package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.AssessmentLink;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 评估结论联动建议 Mapper（14.5 FR-3.30.03）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface AssessmentLinkMapper {

    int insert(AssessmentLink entity);

    AssessmentLink selectById(Long id);

    /**
     * 当前有效版本（active_flag=1），无则 null。
     */
    AssessmentLink selectActiveByAssessmentId(@Param("assessmentId") Long assessmentId);

    /**
     * 某评估的全部留痕（含历史），按 id 倒序。
     */
    List<AssessmentLink> selectTrace(@Param("assessmentId") Long assessmentId);

    /**
     * 确认：status 1 -> 2，写确认人/时间（幂等：非已建议返回 0）。
     */
    int confirm(@Param("id") Long id,
                @Param("operatorId") Long operatorId,
                @Param("operatorName") String operatorName);

    /**
     * 标记已告知：status 2 -> 3，写授权状态/操作人/时间（幂等：已告知返回 0）。
     */
    int notify(@Param("id") Long id,
               @Param("operatorId") Long operatorId,
               @Param("operatorName") String operatorName);

    /**
     * 重算前把当前有效记录置历史（active_flag 1 -> 0），留痕不删。
     */
    int deactivateByAssessmentId(@Param("assessmentId") Long assessmentId);
}
