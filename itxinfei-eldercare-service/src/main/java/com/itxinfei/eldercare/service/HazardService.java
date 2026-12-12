package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.HazardCheckDto;
import com.itxinfei.eldercare.dto.HazardElementSaveDto;
import com.itxinfei.eldercare.dto.HazardRectifyUpdateDto;
import com.itxinfei.eldercare.entity.HazardCheckRecord;
import com.itxinfei.eldercare.entity.HazardElement;
import com.itxinfei.eldercare.vo.HazardCheckRecordVo;
import com.itxinfei.eldercare.vo.HazardElementVo;

/**
 * 重大事故隐患判定工作流 Service（14.5.124 / FR-3.30.07）。
 * <p>
 * 红线：系统只留痕 + 提示，不输出「自动判定合规」结论，不替代监管执法（落地方案 §3）。
 *
 * @author itxinfei-eldercare
 */
public interface HazardService {

    /** 要素库分页（可配、可停用） */
    PageResponse<HazardElementVo> elementPage(HazardElement query, Integer pageNum, Integer pageSize);

    /** 要素详情 */
    HazardElementVo elementDetail(Long id);

    /** 新增 / 修改要素（id 为空走新增），返回要素ID */
    Long saveElement(HazardElementSaveDto dto, Long operatorId, String operatorName);

    /**
     * 提交核查。命中直接判定 → 自动生成「疑似重大隐患」工单；综合判定去重达阈值 → 批量补单。
     *
     * @return 核查记录ID
     */
    Long check(HazardCheckDto dto, Long operatorId, String operatorName);

    /** 核查记录分页（含工单信息） */
    PageResponse<HazardCheckRecordVo> recordPage(HazardCheckRecord query, Integer pageNum, Integer pageSize);

    /** 核查记录详情（含工单信息） */
    HazardCheckRecordVo recordDetail(Long id);

    /** 填报整改措施 / 期限（0/1 状态允许） */
    void updateRectify(Long rectifyId, HazardRectifyUpdateDto dto, Long operatorId);

    /** 销项闭环（0/1 → 2，同步核查记录 → 5 已销项） */
    void closeRectify(Long rectifyId, String closeRemark, Long operatorId, String operatorName);
}
