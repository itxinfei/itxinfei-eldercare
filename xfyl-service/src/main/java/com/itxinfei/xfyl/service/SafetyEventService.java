package com.itxinfei.xfyl.service;

import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.dto.SafetyEventActionDto;
import com.itxinfei.xfyl.dto.SafetyEventReportDto;
import com.itxinfei.xfyl.entity.SafetyEvent;
import com.itxinfei.xfyl.vo.SafetyEventDetailVo;
import com.itxinfei.xfyl.vo.SafetyEventReportVo;

/**
 * 安全监测事件 Service（14.5.115 / FR-3.30.04）
 *
 * @author xfyl
 */
public interface SafetyEventService {

    /** 分页列表（台账） */
    PageResponse<SafetyEvent> page(SafetyEvent query, Integer pageNum, Integer pageSize);

    /** 详情（事件 + 处置轨迹） */
    SafetyEventDetailVo detail(Long id);

    /**
     * 事件上报：接收 → 去重判定（窗口可配，幂等返回既有事件）→ 分级（映射可配）→ 落库 → 通知留痕。
     */
    SafetyEventReportVo report(SafetyEventReportDto dto);

    /**
     * 处置：action=1 转人 / action=2 解除；每次阶段变更新增一行处置轨迹（F14）。
     */
    void handle(Long id, SafetyEventActionDto dto);
}
