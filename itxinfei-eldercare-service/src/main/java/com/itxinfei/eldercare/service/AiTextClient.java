package com.itxinfei.eldercare.service;

import java.util.function.Consumer;

/**
 * 大模型文本生成客户端（14.5 FR-3.26）。
 * <p>
 * 复用智能助手既有配置（itxinfei-eldercare.ai.*，provider=dashscope 且 api-key 非空时才真正出网）。
 * 未配置 / 调用失败时 available()=false 或抛异常，由调用方降级为本地模板生成，
 * 保证无外部凭证环境下功能仍可联调。
 *
 * @author itxinfei-eldercare
 */
public interface AiTextClient {

    /**
     * 当前配置是否可用（provider=dashscope 且 api-key 非空）。
     *
     * @return true 表示可尝试真实调用
     */
    boolean available();

    /**
     * 当前配置的模型标识（用于回答来源标注）。
     *
     * @return 模型名；不可用时返回 provider 标识
     */
    String modelName();

    /**
     * 一次性生成（阻塞）。
     *
     * @param system   系统提示词
     * @param user     用户内容
     * @param maxTokens 最大输出 token
     * @return 模型回答；不可用或失败返回 null
     */
    String complete(String system, String user, int maxTokens);

    /**
     * 流式生成（SSE）。
     *
     * @param system   系统提示词
     * @param user     用户内容
     * @param maxTokens 最大输出 token
     * @param onDelta  每个增量片段回调
     * @param onError  出错回调（错误信息）
     */
    void stream(String system, String user, int maxTokens, Consumer<String> onDelta, Consumer<String> onError);
}
