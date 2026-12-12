package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.dto.AiChatDto;
import com.itxinfei.eldercare.vo.AiChatVo;

/**
 * 智能助手服务接口。
 * <p>
 * 支持两种提供方：mock（默认，按知识库关键词检索返回模拟回答，无需外部凭证）与
 * dashscope（通义千问 OpenAI 兼容接口）。未配置 api-key 时自动降级为 mock。
 */
public interface AiChatService {

    /**
     * 智能对话。
     *
     * @param aiChatDto 对话请求（含提问内容）
     * @return 回答结果
     */
    AiChatVo chat(AiChatDto aiChatDto);

}
