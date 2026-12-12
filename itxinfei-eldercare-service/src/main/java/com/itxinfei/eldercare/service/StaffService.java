package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.StaffSaveDto;
import com.itxinfei.eldercare.entity.StaffSuggested;
import com.itxinfei.eldercare.vo.StaffVo;

/**
 * 员工档案 Service（14.5.100 / FR-3.24.01）。
 *
 * @author itxinfei-eldercare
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
