package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.IncidentAccountabilitySuggested;
import com.itxinfei.eldercare.vo.AccountabilityVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 事故责任认定 Mapper（14.5.99 / FR-3.25.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface IncidentAccountabilitySuggestedMapper {

    int insert(IncidentAccountabilitySuggested entity);

    AccountabilityVo selectByIncidentId(@Param("incidentId") Long incidentId);

    /** 闭环状态 CAS（0/1 → 2） */
    int updateLoopStatus(@Param("id") Long id, @Param("from") String from, @Param("closerId") Long closerId);

    /** 登记整改后推进为「整改中」（0 → 1），不写闭环时间 */
    int updateToProcessing(@Param("id") Long id, @Param("from") String from);

    int deleteByIncidentIds(@Param("ids") Long[] ids);
}
