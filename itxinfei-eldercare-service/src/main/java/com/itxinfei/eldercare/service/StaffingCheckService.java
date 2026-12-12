package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.StaffingCheckDto;
import com.itxinfei.eldercare.entity.StaffingAlert;
import com.itxinfei.eldercare.vo.StaffingCheckVo;
import com.itxinfei.eldercare.vo.StaffingThresholdVo;

import java.util.List;

/**
 * 配备校验 Service（14.5.119 / FR-3.30.05）。
 * <p>
 * 校验逻辑独立成服务，便于 FR-3.24.01 排班落地后在保存链路中复用。
 *
 * @author itxinfei-eldercare
 */
public interface StaffingCheckService {

    /**
     * 配备校验：所需护理员数 = ceil(老人数 / 阈值)；不足则生成缺口预警并返回结果。
     */
    StaffingCheckVo check(StaffingCheckDto dto);

    /** 当前各等级阈值（页面展示用；含停用/未配置状态） */
    List<StaffingThresholdVo> listThresholds();

    /** 预警分页（默认关注 PENDING） */
    PageResponse<StaffingAlert> alertPage(StaffingAlert query, Integer pageNum, Integer pageSize);

    /** 豁免留痕：原因必填 */
    void exempt(Long id, String reason);
}
