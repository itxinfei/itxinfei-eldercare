package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.BiSessionSuggested;
import com.itxinfei.eldercare.vo.BiSessionVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * BI 会话 Mapper（14.5 FR-3.26.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface BiSessionSuggestedMapper {

    /** 条件分页（联查用户昵称） */
    Page<BiSessionVo> selectPage(BiSessionSuggested query);

    /** 主键查询 */
    BiSessionVo selectById(@Param("id") Long id);

    int insert(BiSessionSuggested entity);

    int update(BiSessionSuggested entity);

    int deleteByIds(@Param("ids") Long[] ids);

    /** 结束会话：仅允许进行中→已结束 */
    int finish(@Param("id") Long id, @Param("fromStatus") String fromStatus);
}
