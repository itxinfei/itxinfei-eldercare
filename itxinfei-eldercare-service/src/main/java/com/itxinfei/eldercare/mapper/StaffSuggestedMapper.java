package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.StaffSuggested;
import com.itxinfei.eldercare.vo.StaffVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 员工档案 Mapper（14.5.100 / FR-3.24.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface StaffSuggestedMapper {

    /** 条件分页（联查部门/护理组/绑定用户） */
    Page<StaffVo> selectPage(StaffSuggested query);

    /** 主键查询 */
    StaffVo selectById(@Param("id") Long id);

    /** 下拉列表（默认仅在职） */
    List<StaffVo> selectList(StaffSuggested query);

    int insert(StaffSuggested entity);

    int update(StaffSuggested entity);

    int deleteByIds(@Param("ids") Long[] ids);

    /** 工号唯一性校验 */
    int countByStaffNo(@Param("staffNo") String staffNo, @Param("excludeId") Long excludeId);
}
