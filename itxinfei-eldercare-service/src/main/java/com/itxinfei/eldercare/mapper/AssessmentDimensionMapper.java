package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.AssessmentDimension;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 能力评估维度取值 Mapper（14.5 FR-3.30.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface AssessmentDimensionMapper {

    int insert(AssessmentDimension entity);

    /**
     * 批量写入（草稿保存/更新时整体重写维度行）。
     */
    int insertBatch(@Param("list") List<AssessmentDimension> list);

    List<AssessmentDimension> selectByAssessmentId(Long assessmentId);

    /**
     * 物理删除某评估的维度行（仅草稿态调用，主表逻辑删后行不再可见）。
     */
    int deleteByAssessmentId(Long assessmentId);
}
