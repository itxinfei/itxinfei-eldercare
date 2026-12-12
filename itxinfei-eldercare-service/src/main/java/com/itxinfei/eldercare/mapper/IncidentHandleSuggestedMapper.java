package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.IncidentHandleSuggested;
import com.itxinfei.eldercare.vo.IncidentHandleVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 事故处理留痕 Mapper（14.5.98 / FR-3.25.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface IncidentHandleSuggestedMapper {

    int insert(IncidentHandleSuggested entity);

    /** 按事故查询处理流水（时间升序） */
    List<IncidentHandleVo> selectByIncidentId(@Param("incidentId") Long incidentId);

    int deleteByIncidentIds(@Param("ids") Long[] ids);
}
