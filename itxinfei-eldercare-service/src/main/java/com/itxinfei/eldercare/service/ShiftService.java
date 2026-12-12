package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ShiftSaveDto;
import com.itxinfei.eldercare.entity.ShiftSuggested;
import com.itxinfei.eldercare.vo.ShiftVo;

/**
 * 排班 Service（14.5.100 / FR-3.24.01）。
 *
 * @author itxinfei-eldercare
 */
public interface ShiftService {

    PageResponse<ShiftVo> page(ShiftSuggested query, Integer pageNum, Integer pageSize);

    ShiftVo detail(Long id);

    /** 新增（同一员工同一日期冲突则拒绝） */
    Long save(ShiftSaveDto dto);

    /** 编辑（改动员工/日期时重新做冲突校验） */
    void update(ShiftSaveDto dto);

    /** 发布：0 草稿 → 1 已发布 */
    void publish(Long id);

    /** 撤回：1 已发布 → 2 已撤回 */
    void revoke(Long id);

    void remove(Long[] ids);
}
