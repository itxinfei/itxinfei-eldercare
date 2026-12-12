package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.page.PageMethod;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.HealthReportGenerateDto;
import com.itxinfei.eldercare.entity.HealthAssessmentSuggested;
import com.itxinfei.eldercare.entity.HealthReportSuggested;
import com.itxinfei.eldercare.mapper.HealthAssessmentSuggestedMapper;
import com.itxinfei.eldercare.mapper.HealthReportSuggestedMapper;
import com.itxinfei.eldercare.service.AiTextClient;
import com.itxinfei.eldercare.service.HealthReportService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.vo.HealthAssessmentVo;
import com.itxinfei.eldercare.vo.HealthReportVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * AI 健康报告服务实现（FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class HealthReportServiceImpl implements HealthReportService {

    /** 状态：生成中 */
    public static final String STATUS_GENERATING = "0";
    /** 状态：待复核 */
    public static final String STATUS_PENDING_REVIEW = "1";
    /** 状态：已签署 */
    public static final String STATUS_SIGNED = "2";
    /** 状态：生成失败 */
    public static final String STATUS_FAILED = "3";

    /** 默认报告模板规则键 */
    private static final String RULE_TEMPLATE_DEFAULT = "health.report.template.default";
    /** 报告免责声明规则键 */
    private static final String RULE_DISCLAIMER = "health.report.disclaimer";
    /** LLM 严格模式（true 时模型空结果写失败态）规则键 */
    private static final String RULE_LLM_REQUIRED = "health.report.llm.required";

    private static final String DEFAULT_TEMPLATE_ID = "standard";
    private static final String DEFAULT_DISCLAIMER = "本报告由系统依据健康评估记录自动生成，仅供医生参考，"
            + "不构成诊断证明或医嘱；须医生复核签署后方可生效。";
    private static final String MODEL_TEMPLATE = "mock-template";

    @Resource
    private HealthReportSuggestedMapper healthReportSuggestedMapper;

    @Resource
    private HealthAssessmentSuggestedMapper healthAssessmentSuggestedMapper;

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Resource
    private AiTextClient aiTextClient;

    @Override
    public PageResponse<HealthReportVo> page(HealthReportSuggested query, Integer pageNum, Integer pageSize) {
        PageMethod.startPage(pageNum, pageSize);
        Page<HealthReportVo> page = healthReportSuggestedMapper.selectPage(query);
        PageResponse<HealthReportVo> response = PageResponse.of(page, HealthReportVo.class);
        List<HealthReportVo> records = new ArrayList<>(page.getResult());
        response.setRecords(records);
        return response;
    }

    @Override
    public HealthReportVo detail(Long id) {
        HealthReportVo vo = healthReportSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("报告不存在");
        }
        return vo;
    }

    @Override
    public HealthReportVo generate(HealthReportGenerateDto dto, Long userId) {
        long begin = System.currentTimeMillis();
        HealthAssessmentVo assessment = requireFinishedAssessment(dto.getAssessmentId());
        String templateId = resolveTemplateId(dto.getTemplateId());

        // 幂等：同一评估+模板已有报告且未强制重生成 → 直接返回既有
        HealthReportVo existing = healthReportSuggestedMapper.selectByAssessmentAndTemplate(
                dto.getAssessmentId(), templateId);
        if (existing != null && !Boolean.TRUE.equals(dto.getForceRegenerate())) {
            return existing;
        }

        Generated generated = composeReport(assessment, templateId);

        HealthReportSuggested entity = existing == null ? new HealthReportSuggested() : new HealthReportSuggested();
        if (existing == null) {
            entity.setReportNo(generateReportNo());
            entity.setAssessmentId(dto.getAssessmentId());
            entity.setElderId(assessment.getElderId());
            entity.setCreateBy(userId);
        } else {
            entity.setId(existing.getId());
        }
        entity.setTemplateId(templateId);
        entity.setContent(generated.content());
        entity.setStatus(generated.failed() ? STATUS_FAILED : STATUS_PENDING_REVIEW);
        entity.setVersion(existing == null ? 1 : (existing.getVersion() == null ? 1 : existing.getVersion()) + 1);
        entity.setFailReason(generated.failed() ? generated.failReason() : null);
        entity.setModel(generated.model());
        entity.setPromptTemplateId(generated.promptTemplateId());
        entity.setElapsedMs(System.currentTimeMillis() - begin);
        entity.setUpdateBy(userId);

        if (existing == null) {
            healthReportSuggestedMapper.insert(entity);
        } else {
            healthReportSuggestedMapper.update(entity);
        }
        return detail(entity.getId());
    }

    @Override
    public void stream(HealthReportGenerateDto dto, Long userId,
                       Consumer<String> onChunk, Runnable onDone, Consumer<String> onError) {
        long begin = System.currentTimeMillis();
        HealthAssessmentVo assessment = requireFinishedAssessment(dto.getAssessmentId());
        String templateId = resolveTemplateId(dto.getTemplateId());
        HealthReportVo existing = healthReportSuggestedMapper.selectByAssessmentAndTemplate(
                dto.getAssessmentId(), templateId);
        if (existing != null && !Boolean.TRUE.equals(dto.getForceRegenerate())) {
            onChunk.accept(existing.getContent());
            onDone.run();
            return;
        }

        // 先生成「生成中」占位记录（版本在生成期间展示为上一版 +1 的预期值）
        HealthReportSuggested placeholder = new HealthReportSuggested();
        if (existing == null) {
            placeholder.setReportNo(generateReportNo());
            placeholder.setAssessmentId(dto.getAssessmentId());
            placeholder.setElderId(assessment.getElderId());
            placeholder.setCreateBy(userId);
        } else {
            placeholder.setId(existing.getId());
        }
        placeholder.setTemplateId(templateId);
        placeholder.setContent("");
        placeholder.setStatus(STATUS_GENERATING);
        placeholder.setVersion(existing == null ? 1 : (existing.getVersion() == null ? 1 : existing.getVersion()) + 1);
        placeholder.setUpdateBy(userId);
        if (existing == null) {
            healthReportSuggestedMapper.insert(placeholder);
        } else {
            healthReportSuggestedMapper.update(placeholder);
        }

        try {
            StringBuilder sb = new StringBuilder();
            final String[] err = {null};
            if (aiTextClient.available()) {
                String prompt = buildLlmPrompt(assessment, templateId);
                aiTextClient.stream(buildSystemPrompt(), prompt, 2000, piece -> {
                    sb.append(piece);
                    onChunk.accept(piece);
                }, e -> err[0] = e);
            } else {
                err[0] = "LLM_DISABLED";
            }
            String content;
            String model;
            String promptTemplateId;
            boolean failed = false;
            String failReason = null;
            if (err[0] == null) {
                content = sb.toString().trim();
                model = aiTextClient.modelName();
                promptTemplateId = templateId;
                if (content.isEmpty()) {
                    failed = isLlmRequired();
                    failReason = "模型返回为空";
                }
            } else {
                log.info("健康报告降级本地模板, assessmentId={}, reason={}", assessment.getId(), err[0]);
                content = buildTemplateReport(assessment, templateId);
                model = MODEL_TEMPLATE;
                promptTemplateId = "local-template";
            }
            if (failed) {
                content = "";
            }

            HealthReportSuggested finish = new HealthReportSuggested();
            finish.setId(placeholder.getId());
            finish.setContent(content);
            finish.setStatus(failed ? STATUS_FAILED : STATUS_PENDING_REVIEW);
            finish.setFailReason(failReason);
            finish.setModel(model);
            finish.setPromptTemplateId(promptTemplateId);
            finish.setElapsedMs(System.currentTimeMillis() - begin);
            finish.setUpdateBy(userId);
            healthReportSuggestedMapper.update(finish);
            if (!failed && err[0] != null) {
                onChunk.accept("\n\n> 生成方式：本地模板（大模型未配置），内容供医生参考。");
            }
            onDone.run();
        } catch (Exception e) {
            log.error("健康报告流式生成异常, assessmentId={}", dto.getAssessmentId(), e);
            HealthReportSuggested failed = new HealthReportSuggested();
            failed.setId(placeholder.getId());
            failed.setStatus(STATUS_FAILED);
            failed.setFailReason("生成异常：" + e.getMessage());
            failed.setUpdateBy(userId);
            healthReportSuggestedMapper.update(failed);
            onError.accept(String.valueOf(e.getMessage()));
        }
    }

    @Override
    public HealthReportVo sign(Long id, Long userId) {
        int rows = healthReportSuggestedMapper.sign(id, userId);
        if (rows == 0) {
            throw new BaseException("签署失败：报告不存在或当前状态不是「待复核」");
        }
        return detail(id);
    }

    @Override
    public void remove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return;
        }
        healthReportSuggestedMapper.deleteByIds(ids);
    }

    /* ==================== 内部方法 ==================== */

    /**
     * 校验评估记录存在且已完成。
     */
    private HealthAssessmentVo requireFinishedAssessment(Long assessmentId) {
        if (assessmentId == null) {
            throw new BaseException("请选择评估记录");
        }
        HealthAssessmentVo assessment = healthAssessmentSuggestedMapper.selectById(assessmentId);
        if (assessment == null) {
            throw new BaseException("评估记录不存在");
        }
        if (!"1".equals(assessment.getStatus())) {
            throw new BaseException("仅「已完成」状态的评估记录可生成健康报告，请先完成评估");
        }
        return assessment;
    }

    private String resolveTemplateId(String requested) {
        if (requested != null && !requested.trim().isEmpty()) {
            return requested.trim();
        }
        return opsRuleConfigService.getString(RULE_TEMPLATE_DEFAULT, "template", DEFAULT_TEMPLATE_ID);
    }

    private boolean isLlmRequired() {
        return "true".equalsIgnoreCase(opsRuleConfigService.getString(RULE_LLM_REQUIRED, "required", "false"));
    }

    /**
     * 组装报告内容：LLM 优先，不可用或空结果降级本地模板。
     */
    private Generated composeReport(HealthAssessmentVo assessment, String templateId) {
        if (aiTextClient.available()) {
            String content = aiTextClient.complete(buildSystemPrompt(),
                    buildLlmPrompt(assessment, templateId), 2000);
            if (content != null && !content.trim().isEmpty()) {
                return new Generated(content.trim(), false, null, aiTextClient.modelName(), templateId);
            }
            if (isLlmRequired()) {
                return new Generated("", true, "模型返回为空", aiTextClient.modelName(), templateId);
            }
            log.info("健康报告降级本地模板, assessmentId={}", assessment.getId());
        }
        return new Generated(buildTemplateReport(assessment, templateId),
                false, null, MODEL_TEMPLATE, "local-template");
    }

    private String buildSystemPrompt() {
        return "你是心飞养老院智慧管理系统的报告撰写助手。请依据提供的健康评估数据撰写《AI 健康报告》草稿，"
                + "使用中文 Markdown，结构包含：基本信息、评估结论、作答明细摘要、AI 提示与建议、声明。"
                + "只做数据归纳与护理建议，不给疾病诊断与用药建议；措辞需注明「供医生参考」。";
    }

    private String buildLlmPrompt(HealthAssessmentVo assessment, String templateId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reportTemplate", templateId);
        data.put("assessmentNo", assessment.getAssessmentNo());
        data.put("elderName", assessment.getElderName());
        data.put("assessmentDate", assessment.getAssessmentDate());
        data.put("scaleCode", assessment.getScaleCode());
        data.put("totalScore", assessment.getTotalScore());
        data.put("conclusion", assessment.getConclusion());
        data.put("items", assessment.getItems());
        data.put("disclaimer", disclaimer());
        return cn.hutool.json.JSONUtil.toJsonStr(data);
    }

    /**
     * 本地模板报告（LLM 不可用/失败时的降级产物）。
     */
    private String buildTemplateReport(HealthAssessmentVo assessment, String templateId) {
        StringBuilder sb = new StringBuilder();
        sb.append("# AI 健康报告（草案）\n\n");
        sb.append("- 评估单号：").append(nullToDash(assessment.getAssessmentNo())).append("\n");
        sb.append("- 老人：").append(nullToDash(assessment.getElderName()))
                .append("（ID ").append(assessment.getElderId()).append("）\n");
        sb.append("- 评估日期：").append(nullToDash(assessment.getAssessmentDate())).append("\n");
        sb.append("- 量表：").append(nullToDash(assessment.getScaleCode()))
                .append("　总分：").append(assessment.getTotalScore() == null ? "-" : assessment.getTotalScore()).append("\n");
        sb.append("- 报告模板：").append(templateId).append("\n\n");
        sb.append("## 一、评估结论\n").append(nullToDash(assessment.getConclusion())).append("\n\n");
        sb.append("## 二、作答明细\n```json\n")
                .append(assessment.getItems() == null ? "{}" : assessment.getItems())
                .append("\n```\n\n");
        sb.append("## 三、AI 提示与建议（依评估结果归纳，供医生参考）\n");
        sb.append("1. 结合量表总分与分项表现，关注跌倒、压疮、营养等常见风险；\n");
        sb.append("2. 若分项得分明显偏低，建议复测并加强巡视频次；\n");
        sb.append("3. 以上提示不构成诊断，具体处置以医生临床判断为准。\n\n");
        sb.append("## 四、声明\n").append(disclaimer()).append("\n\n");
        sb.append("> 生成方式：本地模板（大模型未配置），本报告须医生复核签署后生效。");
        return sb.toString();
    }

    private String disclaimer() {
        String value = opsRuleConfigService.getValue(RULE_DISCLAIMER);
        if (value == null || value.trim().isEmpty()) {
            return DEFAULT_DISCLAIMER;
        }
        return value.trim();
    }

    private String generateReportNo() {
        return "RPT" + System.currentTimeMillis();
    }

    private String nullToDash(String text) {
        return text == null || text.trim().isEmpty() ? "-" : text;
    }

    /**
     * 生成产物：正文 + 是否失败 + 失败原因 + 模型标识 + prompt 模板标识。
     */
    private record Generated(String content, boolean failed, String failReason,
                             String model, String promptTemplateId) {
    }
}
