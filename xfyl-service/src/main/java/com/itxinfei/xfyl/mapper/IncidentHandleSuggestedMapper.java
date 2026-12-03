package com.itxinfei.xfyl.mapper;

import com.itxinfei.xfyl.entity.IncidentHandleSuggested;
import com.itxinfei.xfyl.vo.IncidentHandleVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 事故处理留痕 Mapper（14.5.98 / FR-3.25.01）。
 *
 * @author xfyl
 */
@Mapper
public interface IncidentHandleSuggestedMapper {

    int insert(IncidentHandleSuggested entity);

    /** 按事故查询处理流水（时间升序） */
    List<IncidentHandleVo> selectByIncidentId(@Param("incidentId") Long incidentId);

    int deleteByIncidentIds(@Param("ids") Long[] ids);
}
