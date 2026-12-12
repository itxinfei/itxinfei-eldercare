package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.PatrolGenerateDto;
import com.itxinfei.eldercare.dto.PatrolOverdueHandleDto;
import com.itxinfei.eldercare.dto.PatrolRecordSaveDto;
import com.itxinfei.eldercare.entity.PatrolOverdue;
import com.itxinfei.eldercare.entity.PatrolPlan;
import com.itxinfei.eldercare.vo.PatrolGenerateResultVo;
import com.itxinfei.eldercare.vo.PatrolOverdueVo;
import com.itxinfei.eldercare.vo.PatrolPlanVo;

import java.time.LocalDate;

/**
 * 分级巡查服务（14.5.123 / FR-3.30.06）。
 * <p>
 * 口径：计划绑老人（q1_a）；逾期只记录 + 待办可见，不发外部消息（q2_a）；
 * 频次走 FR-3.21 配置并与 FR-3.30.03 共用 {@link PatrolFreqConfig}（q3_a）。
 *
 * @author itxinfei-eldercare
 */
public interface PatrolService {

    /** 计划分页 */
    PageResponse<PatrolPlanVo> planPage(PatrolPlan query, Integer pageNum, Integer pageSize);

    /** 计划详情（含执行留痕） */
    PatrolPlanVo planDetail(Long id);

    /** 按日期 + 班次批量生成计划（对在住老人，幂等） */
    PatrolGenerateResultVo generate(PatrolGenerateDto dto, Long operatorId, String operatorName);

    /** 执行巡查并留痕；逾期计划允许补执行并自动闭环逾期清单 */
    Long execute(PatrolRecordSaveDto dto, Long operatorId, String operatorName);

    /** 扫描到期未执行的计划 → 逾期（xxl-job 与手动接口同逻辑） */
    int scanOverdue(LocalDate shiftDate);

    /** 逾期处理（0→1），同步把计划置为已处理 */
    void handleOverdue(Long id, PatrolOverdueHandleDto dto, Long operatorId, String operatorName);

    /** 逾期明细分页（输出 VO，时间统一 yyyy-MM-dd HH:mm:ss） */
    PageResponse<PatrolOverdueVo> overduePage(PatrolOverdue query, Integer pageNum, Integer pageSize);

    /** 逾期明细详情（输出 VO，时间统一 yyyy-MM-dd HH:mm:ss） */
    PatrolOverdueVo overdueDetail(Long id);
}
