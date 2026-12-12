package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.RectificationSuggested;
import com.itxinfei.eldercare.vo.RectificationVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 事故整改措施 Mapper（14.5.99 / FR-3.25.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface RectificationSuggestedMapper {

    int insert(RectificationSuggested entity);

    int update(RectificationSuggested entity);

    /** 按事故查询整改措施 */
    List<RectificationVo> selectByIncidentId(@Param("incidentId") Long incidentId);

    /** 按责任认定查询整改措施 */
    List<RectificationVo> selectByAccountId(@Param("accountabilityId") Long accountabilityId);

    /** 统计未完成整改数量（status != 2） */
    int countUnfinishedByIncident(@Param("incidentId") Long incidentId);

    int deleteByIncidentIds(@Param("ids") Long[] ids);
}
