package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.dto.AiChatDto;
import com.itxinfei.eldercare.entity.AiKnowledge;
import com.itxinfei.eldercare.mapper.AiKnowledgeMapper;
import com.itxinfei.eldercare.properties.AiConfigProperties;
import com.itxinfei.eldercare.service.AiChatService;
import com.itxinfei.eldercare.vo.AiChatVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 智能助手服务实现。
 * <p>
 * provider=mock 时（默认）：在启用的知识库条目中按关键词匹配（标题/内容/关键词
 * 任一命中即返回对应内容），未命中返回引导性兜底回答，全程无需外部凭证，可离线联调。
 * provider=dashscope 且已配置 api-key 时：调用通义千问 OpenAI 兼容接口生成回答，
 * 并将命中的知识库内容拼入上下文（简化版 RAG）；调用失败自动降级为 mock，不阻断业务。
 */
@Slf4j
@Service
public class AiChatServiceImpl implements AiChatService {

    /**
     * mock 回答来源标识
     */
    private static final String SOURCE_MOCK = "mock";

    /**
     * dashscope 回答来源标识
     */
    private static final String SOURCE_DASHSCOPE = "dashscope";

    /**
     * 兜底回答（无知识命中且 mock 模式）
     */
    private static final String FALLBACK_ANSWER = "该问题暂未收录到机构知识库，"
            + "建议咨询机构前台或护理人员获取准确答复。您也可以尝试询问：入住流程、收费标准、护理项目、退住办理等。";

    /**
     * AI 能力未启用提示
     */
    private static final String DISABLED_ANSWER = "AI 智能助手未启用，请联系系统管理员在配置中开启。";

    @Resource
    private AiKnowledgeMapper aiKnowledgeMapper;

    @Resource
    private AiConfigProperties aiConfigProperties;

    @Override
    public AiChatVo chat(AiChatDto aiChatDto) {
        AiChatVo aiChatVo = new AiChatVo();
        if (!Boolean.TRUE.equals(aiConfigProperties.getEnabled())) {
            aiChatVo.setAnswer(DISABLED_ANSWER);
            aiChatVo.setSource(SOURCE_MOCK);
            return aiChatVo;
        }

        String question = StrUtil.trim(aiChatDto.getQuestion());
        // 知识库检索：标题/内容/关键词任一命中
        List<AiKnowledge> hits = matchKnowledge(question);

        // dashscope 模式：配置了 api-key 才调用真实接口，否则降级 mock
        if ("dashscope".equalsIgnoreCase(aiConfigProperties.getProvider())
                && StrUtil.isNotBlank(aiConfigProperties.getApiKey())) {
            String answer = callDashScope(question, hits);
            if (StrUtil.isNotBlank(answer)) {
                aiChatVo.setAnswer(answer);
                aiChatVo.setSource(SOURCE_DASHSCOPE);
                if (!hits.isEmpty()) {
                    aiChatVo.setHitKnowledgeTitle(hits.get(0).getTitle());
                }
                return aiChatVo;
            }
            log.warn("DashScope 调用失败，降级为 mock 回答, question={}", question);
        }

        // mock 模式
        aiChatVo.setSource(SOURCE_MOCK);
        if (!hits.isEmpty()) {
            AiKnowledge hit = hits.get(0);
            aiChatVo.setHitKnowledgeTitle(hit.getTitle());
            aiChatVo.setAnswer(buildMockAnswer(hit, hits.size()));
        } else {
            aiChatVo.setAnswer(FALLBACK_ANSWER);
        }
        return aiChatVo;
    }

    /**
     * 在启用的知识库条目中做关键词匹配。
     *
     * @param question 提问内容
     * @return 命中的知识条目（最多 3 条）
     */
    private List<AiKnowledge> matchKnowledge(String question) {
        List<AiKnowledge> all = aiKnowledgeMapper.selectAllEnabled();
        if (all == null || all.isEmpty()) {
            return new ArrayList<>();
        }
        return all.stream()
                .filter(k -> isHit(k, question))
                .limit(3)
                .collect(Collectors.toList());
    }

    /**
     * 判断知识条目是否命中提问：标题/内容包含问题，或问题包含条目关键词。
     *
     * @param knowledge 知识条目
     * @param question  提问内容
     * @return 是否命中
     */
    private boolean isHit(AiKnowledge knowledge, String question) {
        if (StrUtil.contains(knowledge.getTitle(), question)
                || StrUtil.contains(question, knowledge.getTitle())) {
            return true;
        }
        if (StrUtil.isNotBlank(knowledge.getContent())
                && StrUtil.contains(knowledge.getContent(), question)) {
            return true;
        }
        if (StrUtil.isNotBlank(knowledge.getKeywords())) {
            String[] keywords = knowledge.getKeywords().split(",");
            for (String keyword : keywords) {
                if (StrUtil.isNotBlank(keyword) && StrUtil.contains(question, StrUtil.trim(keyword))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 组装 mock 回答：命中知识内容 + 相关条目引导。
     *
     * @param hit     首条命中的知识条目
     * @param hitCount 命中总数
     * @return 回答文本
     */
    private String buildMockAnswer(AiKnowledge hit, int hitCount) {
        StringBuilder builder = new StringBuilder();
        builder.append(hit.getContent());
        if (hitCount > 1) {
            builder.append("（该问题共匹配到 ").append(hitCount).append(" 条相关知识，如需更多信息可咨询机构工作人员）");
        }
        return builder.toString();
    }

    /**
     * 调用通义千问 OpenAI 兼容接口（简化版 RAG：命中知识拼入上下文）。
     *
     * @param question 提问内容
     * @param hits     命中的知识条目
     * @return 模型回答，失败返回 null
     */
    private String callDashScope(String question, List<AiKnowledge> hits) {
        try {
            JSONObject body = new JSONObject();
            body.set("model", aiConfigProperties.getModel());
            JSONArray messages = new JSONArray();
            messages.add(new JSONObject().set("role", "system").set("content", aiConfigProperties.getSystemPrompt()));
            if (!hits.isEmpty()) {
                String context = hits.stream().map(k -> k.getTitle() + "：" + k.getContent())
                        .collect(Collectors.joining("\n"));
                messages.add(new JSONObject().set("role", "system")
                        .set("content", "以下是机构知识库中的相关内容，请优先依据这些内容回答：\n" + context));
            }
            messages.add(new JSONObject().set("role", "user").set("content", question));
            body.set("messages", messages);
            body.set("temperature", aiConfigProperties.getTemperature());
            body.set("max_tokens", aiConfigProperties.getMaxTokens());

            try (HttpResponse response = HttpRequest.post(aiConfigProperties.getBaseUrl() + "/chat/completions")
                    .header("Authorization", "Bearer " + aiConfigProperties.getApiKey())
                    .header("Content-Type", "application/json")
                    .body(body.toString())
                    .timeout(30000)
                    .execute()) {
                if (response.getStatus() != 200) {
                    log.warn("DashScope 接口异常, status={}, body={}", response.getStatus(), response.body());
                    return null;
                }
                JSONObject result = JSONUtil.parseObj(response.body());
                JSONArray choices = result.getJSONArray("choices");
                if (choices == null || choices.isEmpty()) {
                    return null;
                }
                return choices.getJSONObject(0).getJSONObject("message").getStr("content");
            }
        } catch (Exception e) {
            log.warn("DashScope 调用异常, question={}", question, e);
            return null;
        }
    }
}
