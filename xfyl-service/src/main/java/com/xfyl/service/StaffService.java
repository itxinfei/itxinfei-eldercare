package com.xfyl.service;

import com.xfyl.base.PageResponse;
import com.xfyl.dto.StaffSaveDto;
import com.xfyl.entity.StaffSuggested;
import com.xfyl.vo.StaffVo;

/**
 * 员工档案 Service（14.5.100 / FR-3.24.01）。
 *
 * @author xfyl
 */
public interface StaffService {

    /** 分页列表（手机号/证件脱敏） */
    PageResponse<StaffVo> page(StaffSuggested query, Integer pageNum, Integer pageSize);

    /** 详情（明文） */
    StaffVo detail(Long id);

    /** 下拉列表（默认在职） */
    java.util.List<StaffVo> list(StaffSuggested query);

    Long save(StaffSaveDto dto);

    void update(StaffSaveDto dto);

    void remove(Long[] ids);
}
