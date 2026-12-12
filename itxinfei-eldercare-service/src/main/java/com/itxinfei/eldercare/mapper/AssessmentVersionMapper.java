package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.AssessmentVersion;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 能力评估版本快照 Mapper（14.5 FR-3.30.02，只读追加）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface AssessmentVersionMapper {

    int insert(AssessmentVersion entity);

    /**
     * 按评估ID查快照列表（版本号升序）。
     */
    List<AssessmentVersion> selectByAssessmentId(Long assessmentId);
}
