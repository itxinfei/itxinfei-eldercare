package com.itxinfei.eldercare.service.impl;

import cn.hutool.json.JSONUtil;
import com.github.pagehelper.page.PageMethod;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.BiAskDto;
import com.itxinfei.eldercare.entity.BiAnswerSuggested;
import com.itxinfei.eldercare.entity.BiSessionSuggested;
import com.itxinfei.eldercare.mapper.BiAnswerSuggestedMapper;
import com.itxinfei.eldercare.mapper.BiSessionSuggestedMapper;
import com.itxinfei.eldercare.mapper.BiStatMapper;
import com.itxinfei.eldercare.service.AiTextClient;
import com.itxinfei.eldercare.service.BiChatService;
import com.itxinfei.eldercare.service.BiMetricRegistry;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.BiAnswerVo;
import com.itxinfei.eldercare.vo.BiMetricVo;
import com.itxinfei.eldercare.vo.BiSessionVo;
import com.itxinfei.eldercare.vo.RoleVo;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 对话式 BI 服务实现（FR-3.26.01）。
 * <p>
 * 流程：会话（可自动新建）→ 指标域路由（白名单 + 关键词）→ 预定义聚合查询
 * （超管不限 / 非超管按可见用户集合过滤归属人列）→ LLM 生成回答（失败降级模板）
 * → 落库 bi_answer_suggested。全程只读聚合，不执行任意 SQL。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class BiChatServiceImpl implements BiChatService {

    /** 模型标识：本地模板（LLM 未配置或调用失败时的降级产物） */
    private static final String MODEL_TEMPLATE = "mock-template";

    /** 回答来源：指标数据 */
    private static final String SOURCE_METRIC = "metric-data";

    /** 回答来源：超出指标范围 */
    private static final String SOURCE_OUT_OF_SCOPE = "out-of-scope";

    /** 无可见数据提示 */
    private static final String NO_VISIBLE_DATA = "当前账号在该指标域下暂无可见数据（数据范围限制），"
            + "如需查看请确认账号部门与角色的数据权限设置。";

    @Resource
    private BiSessionSuggestedMapper biSessionSuggestedMapper;

    @Resource
    private BiAnswerSuggestedMapper biAnswerSuggestedMapper;

    @Resource
    private BiStatMapper biStatMapper;

    @Resource
    private BiMetricRegistry biMetricRegistry;

    @Resource
    private AiTextClient aiTextClient;

    @Override
    public PageResponse<BiSessionVo> pageSession(BiSessionSuggested query, Integer pageNum, Integer pageSize) {
        PageMethod.startPage(pageNum, pageSize);
        com.github.pagehelper.Page<BiSessionVo> page = biSessionSuggestedMapper.selectPage(query);
        PageResponse<BiSessionVo> response = PageResponse.of(page, BiSessionVo.class);
        List<BiSessionVo> records = new ArrayList<>();
        for (BiSessionVo vo : page.getResult()) {
            records.add(vo);
        }
        response.setRecords(records);
        return response;
    }

    @Override
    public Long saveSession(BiSessionSuggested entity) {
        if (entity.getUserId() == null) {
            entity.setUserId(UserThreadLocal.getMgtUserId());
        }
        if (entity.getTitle() == null || entity.getTitle().trim().isEmpty()) {
            entity.setTitle("新的对话");
        }
        if (entity.getStatus() == null) {
            entity.setStatus("0");
        }
        biSessionSuggestedMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public void finishSession(Long id) {
        int rows = biSessionSuggestedMapper.finish(id, "0");
        if (rows == 0) {
            throw new BaseException("会话不存在或已结束");
        }
    }

    @Override
    public BiAnswerVo ask(BiAskDto dto, Long userId) {
        long begin = System.currentTimeMillis();
        BiSessionSuggested session = getOrCreateSession(dto, userId);
        String question = dto.getQuestion().trim();

        BiAnswerVo result = new BiAnswerVo();
        result.setSessionId(session.getId());
        result.setQuestion(question);
        result.setStreamFlag("0");

        AnswerDraft draft = composeAnswer(question);
        result.setMetricCode(draft.metricCode());
        result.setAnswer(draft.text());
        result.setSource(draft.source());
        result.setModel(draft.model());
        result.setElapsedMs(System.currentTimeMillis() - begin);

        BiAnswerSuggested entity = new BiAnswerSuggested();
        entity.setSessionId(session.getId());
        entity.setMetricCode(draft.metricCode());
        entity.setQuestion(question);
        entity.setAnswer(draft.text());
        entity.setSource(draft.source());
        entity.setModel(draft.model());
        entity.setStreamFlag("0");
        entity.setElapsedMs(result.getElapsedMs());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        biAnswerSuggestedMapper.insert(entity);
        result.setId(entity.getId());
        return result;
    }

    @Override
    public void stream(BiAskDto dto, Long userId, Consumer<String> onChunk, Runnable onDone, Consumer<String> onError) {
        long begin = System.currentTimeMillis();
        BiSessionSuggested session = getOrCreateSession(dto, userId);
        String question = dto.getQuestion().trim();

        BiMetricRegistry.BiMetricProvider provider = biMetricRegistry.route(question);
        String metricCode = provider == null ? null : provider.code();
        String metricName = provider == null ? "" : provider.name();

        String text;
        String source;
        String model;
        if (provider == null) {
            text = outOfScopeText(question);
            source = SOURCE_OUT_OF_SCOPE;
            model = MODEL_TEMPLATE;
            onChunk.accept(text);
        } else if (!aiTextClient.available()) {
            // LLM 未配置：直接输出模板结果（标注来源）
            text = buildTemplateAnswer(provider, fetchData(provider));
            source = SOURCE_METRIC;
            model = MODEL_TEMPLATE;
            onChunk.accept(text);
        } else {
            String dataJson = JSONUtil.toJsonStr(fetchData(provider));
            String prompt = buildLlmPrompt(provider, metricName, dataJson, question);
            StringBuilder sb = new StringBuilder();
            final String[] err = {null};
            aiTextClient.stream(buildSystemPrompt(), prompt, 800, piece -> {
                sb.append(piece);
                onChunk.accept(piece);
            }, e -> err[0] = e);
            if (err[0] != null) {
                log.warn("BI 流式生成失败，降级模板, sessionId={}, err={}", session.getId(), err[0]);
                text = buildTemplateAnswer(provider, fetchData(provider));
                onChunk.accept("\n\n（模型调用失败，以下为本地模板结果）\n" + text);
                model = MODEL_TEMPLATE;
            } else {
                text = sb.toString().trim();
                model = aiTextClient.modelName();
            }
            source = SOURCE_METRIC;
        }

        BiAnswerSuggested entity = new BiAnswerSuggested();
        entity.setSessionId(session.getId());
        entity.setMetricCode(metricCode);
        entity.setQuestion(question);
        entity.setAnswer(text);
        entity.setSource(source);
        entity.setModel(model);
        entity.setStreamFlag("1");
        entity.setElapsedMs(System.currentTimeMillis() - begin);
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        biAnswerSuggestedMapper.insert(entity);

        updateSessionTitleIfAbsent(session, question);
        onDone.run();
    }

    @Override
    public List<BiAnswerVo> answerList(Long sessionId) {
        return biAnswerSuggestedMapper.selectBySessionId(sessionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeSession(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return;
        }
        for (Long id : ids) {
            biAnswerSuggestedMapper.deleteBySessionId(id);
            biSessionSuggestedMapper.deleteByIds(new Long[]{id});
        }
    }

    @Override
    public List<BiMetricVo> metrics() {
        return biMetricRegistry.listMetrics();
    }

    /* ==================== 内部方法 ==================== */

    /**
     * 获取或创建会话：dto.sessionId 为空则新建（标题取首问摘要）。
     */
    private BiSessionSuggested getOrCreateSession(BiAskDto dto, Long userId) {
        if (dto.getSessionId() != null) {
            BiSessionVo existing = biSessionSuggestedMapper.selectById(dto.getSessionId());
            if (existing == null) {
                throw new BaseException("会话不存在");
            }
            BiSessionSuggested session = new BiSessionSuggested();
            session.setId(existing.getId());
            session.setTitle(existing.getTitle());
            return session;
        }
        BiSessionSuggested session = new BiSessionSuggested();
        session.setUserId(userId);
        session.setTitle(summary(dto.getQuestion(), 12));
        session.setStatus("0");
        biSessionSuggestedMapper.insert(session);
        return session;
    }

    /**
     * 组装非流式回答：优先 LLM，失败降级模板；未命中指标域给出范围外提示。
     */
    private AnswerDraft composeAnswer(String question) {
        BiMetricRegistry.BiMetricProvider provider = biMetricRegistry.route(question);
        if (provider == null) {
            return new AnswerDraft(null, outOfScopeText(question), SOURCE_OUT_OF_SCOPE, MODEL_TEMPLATE);
        }
        Map<String, Object> data = fetchData(provider);
        if (aiTextClient.available()) {
            String prompt = buildLlmPrompt(provider, provider.name(), JSONUtil.toJsonStr(data), question);
            String answer = aiTextClient.complete(buildSystemPrompt(), prompt, 800);
            if (answer != null && !answer.trim().isEmpty()) {
                return new AnswerDraft(provider.code(), answer.trim(), SOURCE_METRIC, aiTextClient.modelName());
            }
            log.warn("BI 生成失败，降级模板, metric={}", provider.code());
        }
        return new AnswerDraft(provider.code(), buildTemplateAnswer(provider, data), SOURCE_METRIC, MODEL_TEMPLATE);
    }

    /**
     * 查询指标域数据：无可见数据时返回空 map（由模板给出说明）。
     */
    private Map<String, Object> fetchData(BiMetricRegistry.BiMetricProvider provider) {
        BiMetricRegistry.BiQueryScope scope = resolveScope();
        if (scope.emptyResult()) {
            return Map.of();
        }
        return provider.fetch(scope);
    }

    /**
     * 解析当前用户的数据范围：超管不限；否则解析可见用户 id 集合（五档）。
     */
    private BiMetricRegistry.BiQueryScope resolveScope() {
        UserVo user = currentUser();
        boolean unlimited = isAdmin(user);
        if (unlimited) {
            return new BiMetricRegistry.BiQueryScope(true, null);
        }
        List<String> scopes = new ArrayList<>();
        List<Long> roleIds = new ArrayList<>();
        if (user.getRoleList() != null) {
            for (RoleVo role : user.getRoleList()) {
                if (role.getDataScope() != null) {
                    scopes.add(role.getDataScope());
                }
                if (role.getId() != null) {
                    roleIds.add(role.getId());
                }
            }
        }
        List<Long> userIds = biStatMapper.selectVisibleUserIds(
                user.getId(), user.getDeptNo(), scopes, roleIds);
        return new BiMetricRegistry.BiQueryScope(false, userIds == null ? new ArrayList<>() : userIds);
    }

    private UserVo currentUser() {
        String subject = UserThreadLocal.getSubject();
        UserVo user = subject == null ? null : JSONUtil.toBean(subject, UserVo.class);
        if (user == null) {
            throw new BaseException("登录状态失效，请重新登录");
        }
        return user;
    }

    private boolean isAdmin(UserVo user) {
        Set<String> labels = user.getRoleLabels();
        if (labels != null && !labels.isEmpty()) {
            return labels.contains("admin");
        }
        return "admin".equals(user.getUsername());
    }

    /**
     * 生成系统提示词：约束只依据给定指标数据回答，并给出合规边界。
     */
    private String buildSystemPrompt() {
        return "你是心飞养老院智慧管理系统的数据分析助手。请仅依据用户提供的指标数据回答，"
                + "不要编造数据；回答简洁、客观，使用中文，可用 Markdown 列表；"
                + "涉及医疗结论时只做数据描述与风险提示，不给诊断或用药建议。";
    }

    /**
     * 组装 LLM 提示词：指标域、数据 JSON 与原始问题。
     */
    private String buildLlmPrompt(BiMetricRegistry.BiMetricProvider provider, String metricName,
                                  String dataJson, String question) {
        return "指标域：" + provider.code() + "（" + metricName + "）\n"
                + "当前数据（JSON）：" + dataJson + "\n"
                + "用户问题：" + question;
    }

    /**
     * 本地模板回答（LLM 不可用/失败时）：以 Markdown 列表呈现指标数据。
     */
    private String buildTemplateAnswer(BiMetricRegistry.BiMetricProvider provider, Map<String, Object> data) {
        StringBuilder sb = new StringBuilder();
        sb.append("**").append(provider.name()).append("（").append(provider.code()).append("）**\n\n");
        if (data == null || data.isEmpty()) {
            sb.append(NO_VISIBLE_DATA);
            return sb.toString();
        }
        sb.append("| 指标 | 数值 |\n| --- | --- |\n");
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            sb.append("| ").append(label(entry.getKey())).append(" | ")
                    .append(entry.getValue() == null ? "-" : entry.getValue()).append(" |\n");
        }
        sb.append("\n> 数据来源：机构运营系统预定义指标统计（生成方式：本地模板，LLM 未配置）。")
                .append("统计口径详见规则中心说明，最终以业务确认为准。");
        return sb.toString();
    }

    /**
     * 指标字段中文标签。
     */
    private String label(String key) {
        return switch (key) {
            case "total" -> "总数";
            case "occupied" -> "已占用";
            case "free" -> "空闲";
            case "occupancyRate" -> "占用率(%)";
            case "active" -> "在住人数";
            case "month" -> "统计月份";
            case "count" -> "数量";
            case "days" -> "统计天数";
            case "unit" -> "单位";
            default -> key;
        };
    }

    /**
     * 超出指标范围的提示文案。
     */
    private String outOfScopeText(String question) {
        List<BiMetricVo> metrics = biMetricRegistry.listMetrics();
        StringBuilder sb = new StringBuilder();
        sb.append("您的问题「").append(question).append("」暂不在对话式 BI 的指标范围内。\n\n");
        if (!metrics.isEmpty()) {
            sb.append("当前支持以下指标域（可点击示例提问）：\n");
            for (BiMetricVo metric : metrics) {
                sb.append("- **").append(metric.getName()).append("**（").append(metric.getCode())
                        .append("）：").append(metric.getExample()).append("\n");
            }
        }
        sb.append("\n如需其他维度分析，请联系系统管理员在规则中心调整指标域配置。");
        return sb.toString();
    }

    /**
     * 更新会话标题（仅当仍为默认标题时取首问摘要）。
     */
    private void updateSessionTitleIfAbsent(BiSessionSuggested session, String question) {
        if ("新的对话".equals(session.getTitle())) {
            BiSessionSuggested update = new BiSessionSuggested();
            update.setId(session.getId());
            update.setTitle(summary(question, 12));
            biSessionSuggestedMapper.update(update);
        }
    }

    private String summary(String text, int max) {
        if (text == null) {
            return "新的对话";
        }
        String clean = text.replaceAll("\\s+", "");
        return clean.length() <= max ? clean : clean.substring(0, max);
    }

    /**
     * 回答草稿：正文 + 来源标识。
     */
    private record AnswerDraft(String metricCode, String text, String source, String model) {
    }
}
