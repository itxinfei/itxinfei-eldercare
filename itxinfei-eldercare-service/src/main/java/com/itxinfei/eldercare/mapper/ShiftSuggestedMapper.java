package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.ShiftSuggested;
import com.itxinfei.eldercare.vo.ShiftVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 排班 Mapper（14.5.100 / FR-3.24.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface ShiftSuggestedMapper {

    /** 条件分页（联查员工姓名与部门） */
    Page<ShiftVo> selectPage(ShiftSuggested query);

    /** 主键查询 */
    ShiftVo selectById(@Param("id") Long id);

    int insert(ShiftSuggested entity);

    int update(ShiftSuggested entity);

    int deleteByIds(@Param("ids") Long[] ids);

    /** 冲突校验：同员工同日期已有记录 */
    ShiftSuggested selectByStaffAndDate(@Param("staffId") Long staffId,
                                        @Param("shiftDate") String shiftDate);

    /** 发布/撤回（CAS） */
    int updateStatus(@Param("id") Long id,
                     @Param("fromStatus") String fromStatus,
                     @Param("toStatus") String toStatus);
}
