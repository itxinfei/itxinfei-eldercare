package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.entity.ElderAssessment;
import com.itxinfei.eldercare.vo.AssessmentLinkVo;

import java.util.List;

/**
 * 评估结论联动服务（14.5 FR-3.30.03）。
 * <p>
 * 职责：结论 → 护理计划建议、等级 → 分级巡查频次映射、告知状态位；
 * 只出建议与留痕，不写既有护理计划表（不替代 3.16 / 不改 3.05）。
 *
 * @author itxinfei-eldercare
 */
public interface AssessmentLinkService {

    /**
     * 某评估的联动链留痕（含历史版本，当前有效排最前）。
     */
    List<AssessmentLinkVo> trace(Long assessmentId);

    /**
     * 生成联动建议：按 assessmentId 幂等，已有有效版本直接返回。
     *
     * @return 当前有效版本ID
     */
    Long linkPlan(Long assessmentId, Long operatorId, String operatorName);

    /**
     * 确认联动建议（仅置状态留痕，状态 1 -> 2；已确认/已告知幂等返回）。
     */
    void confirm(Long assessmentId, Long operatorId, String operatorName);

    /**
     * 手动重算：校验通过后旧有效记录置历史（active_flag=0），再生成新建议。
     *
     * @return 新生效版本ID
     */
    Long rebuild(Long assessmentId, Long operatorId, String operatorName);

    /**
     * 标记已告知：校验「AI 健康报告」单独同意（FR-3.28.01），授权通过才置 3。
     * 只置状态位，不真发消息。
     */
    void notify(Long assessmentId, Long operatorId, String operatorName);

    /**
     * 评估确认后的自动联动入口：独立事务 + 全量兜底，任何异常只告警不阻塞评估确认
     * （对齐退住联动口径）。入参传评估快照，规避新事务读不到主事务未提交状态的问题。
     */
    void autoSuggestOnConfirm(ElderAssessment assessment, Long operatorId, String operatorName);
}
