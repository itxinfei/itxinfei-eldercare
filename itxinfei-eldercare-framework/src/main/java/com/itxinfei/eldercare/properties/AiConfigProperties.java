package com.itxinfei.eldercare.properties;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * AI 智能能力配置。
 * <p>
 * provider 支持 mock（默认，无需外部凭证，返回知识库命中的模拟回答）与 dashscope
 * （通义千问 OpenAI 兼容接口，需配置 api-key）。未配置 api-key 时自动降级为 mock，
 * 保证应用在无外部依赖环境下仍可启动与联调。
 */
@Setter
@Getter
@NoArgsConstructor
@ToString
@Configuration
@ConfigurationProperties(prefix = "itxinfei-eldercare.ai")
public class AiConfigProperties {

    /**
     * 是否启用 AI 能力，默认启用
     */
    private Boolean enabled = Boolean.TRUE;

    /**
     * 提供方：mock / dashscope，默认 mock
     */
    private String provider = "mock";

    /**
     * 模型服务 API Key（dashscope 必填，mock 忽略）
     */
    private String apiKey;

    /**
     * OpenAI 兼容接口地址，默认通义千问兼容端点
     */
    private String baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1";

    /**
     * 模型名称，默认 qwen-turbo
     */
    private String model = "qwen-turbo";

    /**
     * 回答最大 token 数
     */
    private Integer maxTokens = 512;

    /**
     * 采样温度，默认 0.7
     */
    private Double temperature = 0.7;

    /**
     * 系统提示词：约束回答范围与合规边界
     */
    private String systemPrompt = "你是心飞养老院智慧管理系统的智能助手。请基于养老机构业务知识库回答，"
            + "回答需客观、简洁、合规；不提供医疗诊断或用药建议，涉及医疗问题请提醒咨询专业医护人员；"
            + "不回答与养老业务无关或违法违规的问题。";
}
