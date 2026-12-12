package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.AccountabilityDto;
import com.itxinfei.eldercare.dto.IncidentSaveDto;
import com.itxinfei.eldercare.dto.RectificationDto;
import com.itxinfei.eldercare.entity.IncidentSuggested;
import com.itxinfei.eldercare.vo.IncidentDetailVo;
import com.itxinfei.eldercare.vo.IncidentVo;

/**
 * 事故管理 Service（14.5.98 / FR-3.25.01 + 14.5.99 / FR-3.25.02）。
 *
 * @author itxinfei-eldercare
 */
public interface IncidentService {

    PageResponse<IncidentVo> page(IncidentSuggested query, Integer pageNum, Integer pageSize);

    IncidentDetailVo detail(Long id);

    Long save(IncidentSaveDto dto);

    void update(IncidentSaveDto dto);

    void remove(Long[] ids);

    /** 上报：0→1 */
    void report(Long id, String opinion);

    /** 处置：1→2 */
    void handle(Long id, String opinion);

    /** 复核：2→3 */
    void review(Long id, String opinion);

    /** 结案：3→4 */
    void close(Long id, String opinion);

    /** 责任认定（仅已结案事故） */
    Long accountability(AccountabilityDto dto);

    /** 新增整改措施（同时推进闭环状态为整改中） */
    Long addRectification(RectificationDto dto);

    /** 更新整改措施 / 状态 */
    void updateRectification(RectificationDto dto);

    /** 闭环确认（须无未完成整改） */
    void closeLoop(Long incidentId);
}
