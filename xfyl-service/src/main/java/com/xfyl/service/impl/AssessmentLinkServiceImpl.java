package com.xfyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.xfyl.entity.AssessmentLink;
import com.xfyl.entity.ElderAssessment;
import com.xfyl.enums.AssessmentLinkStatus;
import com.xfyl.enums.AssessmentStatus;
import com.xfyl.enums.CareGrade;
import com.xfyl.enums.ConsentPurpose;
import com.xfyl.exception.BaseException;
import com.xfyl.mapper.AssessmentLinkMapper;
import com.xfyl.mapper.ElderAssessmentMapper;
import com.xfyl.service.AssessmentLinkService;
import com.xfyl.service.ConsentService;
import com.xfyl.service.OpsRuleConfigService;
import com.xfyl.vo.AssessmentLinkVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 评估结论联动服务实现（14.5 FR-3.30.03）。
 *
 * <p>口径：结论 → 护理计划建议、等级 → 分级巡查频次映射、告知状态位；只出建议与留痕，
 * 不写既有护理计划表。规则走运营配置中心（FR-3.21），未配置时用下方代码默认值兜底；
 * 等级键缺失视为映射未配置，拒绝生成并告警（F08）。默认模板为建议值，待业务确认
 * （Q-232 计划项 / Q-233 巡查频次）。</p>
 *
 * @author xfyl
 */
@Slf4j
@Service
public class AssessmentLinkServiceImpl implements AssessmentLinkService {

    /** 等级 → 巡查频次映射规则键（FR-3.21 配置化） */
    private static final String RULE_PATROL_FREQ = "assessment.levelPatrolFreq";

    /** 等级 → 护理计划建议项规则键（值为 JSON 数组串） */
    private static final String RULE_PLAN_ITEMS = "assessment.levelPlanItems";

    /** 告知授权用途：复用 FR-3.28.01「AI 健康报告」（评估结论类），不新增用途枚举 */
    private static final String CONSENT_PURPOSE = ConsentPurpose.AI_HEALTH_REPORT.name();

    /** 默认巡查频次映射：与 docs/sql/fr330_assessment_link.sql 种子一致；建议值待业务确认（Q-233） */
    private static final Map<String, String> DEFAULT_PATROL_FREQ = Map.of(
            "能力完好", "每日1次",
            "轻度失能", "每日2次",
            "中度失能", "每日3次",
            "中重度失能", "每2小时1次",
            "重度失能", "每小时1次");

    /** 默认护理计划建议项：与 SQL 种子一致；建议值待业务确认（Q-232） */
    private static final Map<String, String> DEFAULT_PLAN_ITEMS = Map.of(
            "能力完好", "[{\"item\":\"健康宣教\",\"freq\":\"每周1次\"}]",
            "轻度失能", "[{\"item\":\"生活照料\",\"freq\":\"每日1次\"},{\"item\":\"康复训练\",\"freq\":\"每周3次\"}]",
            "中度失能", "[{\"item\":\"生活照料\",\"freq\":\"每日2次\"},{\"item\":\"体征巡查\",\"freq\":\"每日3次\"}]",
            "中重度失能", "[{\"item\":\"生活照料\",\"freq\":\"每日3次\"},{\"item\":\"体征巡查\",\"freq\":\"每2小时1次\"}]",
            "重度失能", "[{\"item\":\"生活照料\",\"freq\":\"每日4次\"},{\"item\":\"体征巡查\",\"freq\":\"每小时1次\"}]");

    @Resource
    private AssessmentLinkMapper linkMapper;
    @Resource
    private ElderAssessmentMapper assessmentMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;
    @Resource
    private ConsentService consentService;

    // ==================== 查询 ====================

    @Override
    public List<AssessmentLinkVo> trace(Long assessmentId) {
        requireAssessment(assessmentId);
        List<AssessmentLinkVo> list = new ArrayList<>();
        for (AssessmentLink entity : linkMapper.selectTrace(assessmentId)) {
            AssessmentLinkVo vo = new AssessmentLinkVo();
            BeanUtil.copyProperties(entity, vo);
            list.add(vo);
        }
        return list;
    }

    // ==================== 生成 / 重算 / 确认 / 告知 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long linkPlan(Long assessmentId, Long operatorId, String operatorName) {
        ElderAssessment assessment = requireConfirmed(assessmentId);
        AssessmentLink exists = linkMapper.selectActiveByAssessmentId(assessmentId);
        if (exists != null) {
            return exists.getId();
        }
        AssessmentLink link = buildLink(assessment, "手动生成联动建议");
        return insertLink(link, operatorId, operatorName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long assessmentId, Long operatorId, String operatorName) {
        AssessmentLink active = requireActive(assessmentId);
        if (AssessmentLinkStatus.CONFIRMED.getCode().equals(active.getStatus())
                || AssessmentLinkStatus.NOTIFIED.getCode().equals(active.getStatus())) {
            return;
        }
        int rows = linkMapper.confirm(active.getId(), operatorId, operatorName);
        if (rows == 0) {
            throw new BaseException("联动建议状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long rebuild(Long assessmentId, Long operatorId, String operatorName) {
        ElderAssessment assessment = requireConfirmed(assessmentId);
        // 先构建校验（结论/映射缺失直接拒绝），再动旧记录，避免校验失败却把旧的置历史
        AssessmentLink link = buildLink(assessment, "手动重算生成");
        linkMapper.deactivateByAssessmentId(assessmentId);
        return insertLink(link, operatorId, operatorName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void notify(Long assessmentId, Long operatorId, String operatorName) {
        AssessmentLink active = requireActive(assessmentId);
        if (AssessmentLinkStatus.NOTIFIED.getCode().equals(active.getStatus())) {
            return;
        }
        if (!AssessmentLinkStatus.CONFIRMED.getCode().equals(active.getStatus())) {
            throw new BaseException("请先确认联动建议再标记告知");
        }
        if (!consentService.isPurposeGranted(active.getElderId(), CONSENT_PURPOSE)) {
            throw new BaseException("未完成「" + ConsentPurpose.AI_HEALTH_REPORT.getLabel()
                    + "」单独同意授权，不能标记已告知");
        }
        int rows = linkMapper.notify(active.getId(), operatorId, operatorName);
        if (rows == 0) {
            throw new BaseException("联动建议状态已变化，请刷新后重试");
        }
    }

    // ==================== 自动联动挂点 ====================

    /**
     * 评估确认后的自动生成：独立事务，全量兜底只告警（对齐退住联动「静默降级」口径）。
     * 入参传评估快照，规避新事务读不到主事务未提交状态。
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void autoSuggestOnConfirm(ElderAssessment assessment, Long operatorId, String operatorName) {
        try {
            if (assessment == null || assessment.getId() == null) {
                return;
            }
            if (linkMapper.selectActiveByAssessmentId(assessment.getId()) != null) {
                return;
            }
            AssessmentLink link = buildLink(assessment, "评估确认自动生成");
            insertLink(link, operatorId, operatorName);
        } catch (Exception e) {
            log.warn("评估[{}]联动建议自动生成失败，不影响评估确认：{}", assessment.getId(), e.getMessage());
        }
    }

    // ==================== 内部方法 ====================

    private ElderAssessment requireAssessment(Long assessmentId) {
        ElderAssessment entity = assessmentMapper.selectById(assessmentId);
        if (entity == null) {
            throw new BaseException("评估不存在");
        }
        return entity;
    }

    /** 手动路径守卫：评估须已确认（F03-1 P1）。 */
    private ElderAssessment requireConfirmed(Long assessmentId) {
        ElderAssessment entity = requireAssessment(assessmentId);
        if (!AssessmentStatus.CONFIRMED.getCode().equals(entity.getStatus())) {
            throw new BaseException("评估尚未确认，不能生成联动建议");
        }
        return entity;
    }

    private AssessmentLink requireActive(Long assessmentId) {
        AssessmentLink active = linkMapper.selectActiveByAssessmentId(assessmentId);
        if (active == null) {
            throw new BaseException("暂无联动建议，请先生成");
        }
        return active;
    }

    /**
     * 按评估快照构建建议实体（不落库）：结论为空拒绝（F13），等级映射缺失拒绝并告警（F08）。
     */
    private AssessmentLink buildLink(ElderAssessment assessment, String remark) {
        if (StrUtil.isBlank(assessment.getConclusion())) {
            throw new BaseException("评估结论为空，不能生成联动建议");
        }
        String levelName = StrUtil.isNotBlank(assessment.getCareLevel())
                ? assessment.getCareLevel()
                : (assessment.getTotalScore() != null ? CareGrade.ofTotal(assessment.getTotalScore()).getName() : null);
        if (StrUtil.isBlank(levelName)) {
            throw new BaseException("缺少护理等级，不能生成联动建议");
        }

        String patrolFreq = opsRuleConfigService.getString(RULE_PATROL_FREQ, levelName,
                DEFAULT_PATROL_FREQ.get(levelName));
        if (StrUtil.isBlank(patrolFreq)) {
            throw new BaseException("等级[" + levelName + "]未配置巡查频次映射，请先在运营配置中心维护规则 "
                    + RULE_PATROL_FREQ);
        }

        String planItemsRaw = opsRuleConfigService.getString(RULE_PLAN_ITEMS, levelName,
                DEFAULT_PLAN_ITEMS.get(levelName));
        if (StrUtil.isBlank(planItemsRaw)) {
            throw new BaseException("等级[" + levelName + "]未配置护理计划建议项，请先在运营配置中心维护规则 "
                    + RULE_PLAN_ITEMS);
        }
        String planItems;
        try {
            planItems = JSONUtil.parseArray(planItemsRaw).toString();
        } catch (Exception e) {
            throw new BaseException("规则 " + RULE_PLAN_ITEMS + " 中等级[" + levelName + "]取值不是合法 JSON 数组");
        }

        AssessmentLink link = new AssessmentLink();
        link.setAssessmentId(assessment.getId());
        link.setElderId(assessment.getElderId());
        link.setAssessmentNo(assessment.getAssessmentNo());
        link.setVersionNo(assessment.getVersionNo());
        link.setLevelName(levelName);
        link.setTotalScore(assessment.getTotalScore());
        link.setPlanItems(planItems);
        link.setPatrolFreq(patrolFreq);
        link.setStatus(AssessmentLinkStatus.SUGGESTED.getCode());
        link.setConsentStatus("0");
        link.setActiveFlag("1");
        link.setRemark(remark);
        return link;
    }

    private Long insertLink(AssessmentLink link, Long operatorId, String operatorName) {
        link.setCreateBy(operatorId);
        link.setUpdateBy(operatorId);
        linkMapper.insert(link);
        log.info("评估[{}]联动建议已生成：id={} 等级={} 操作人={}", link.getAssessmentId(), link.getId(),
                link.getLevelName(), operatorName);
        return link.getId();
    }
}
