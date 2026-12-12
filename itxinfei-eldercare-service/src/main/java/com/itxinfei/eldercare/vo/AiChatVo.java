package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 智能助手对话响应 VO。
 */
@Data
@ApiModel(description = "智能助手对话响应")
public class AiChatVo {

    /**
     * 回答内容
     */
    @ApiModelProperty(value = "回答内容")
    private String answer;

    /**
     * 回答来源：mock / dashscope
     */
    @ApiModelProperty(value = "回答来源")
    private String source;

    /**
     * 命中的知识库条目标题（mock 模式下返回，便于人工核对）
     */
    @ApiModelProperty(value = "命中的知识库条目标题")
    private String hitKnowledgeTitle;

}
