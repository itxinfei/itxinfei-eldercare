package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.IncidentSuggested;
import com.itxinfei.eldercare.vo.IncidentVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 事故记录 Mapper（14.5.98 / FR-3.25.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface IncidentSuggestedMapper {

    /** 条件分页（联查老人姓名） */
    Page<IncidentVo> selectPage(IncidentSuggested query);

    /** 主键查询 */
    IncidentVo selectById(@Param("id") Long id);

    int insert(IncidentSuggested entity);

    int update(IncidentSuggested entity);

    int deleteByIds(@Param("ids") Long[] ids);

    /** 状态 CAS：仅当当前状态 = from 时更新为 to，返回受影响行数 */
    int updateStatus(@Param("id") Long id, @Param("from") String from, @Param("to") String to);

    /** 结案时间回写（CAS 内一并处理） */
    int updateCloseTime(@Param("id") Long id, @Param("from") String from);
}
