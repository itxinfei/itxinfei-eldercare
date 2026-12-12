package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 智能助手对话请求 DTO。
 */
@Data
@ApiModel(description = "智能助手对话请求")
public class AiChatDto {

    /**
     * 用户提问内容
     */
    @NotBlank(message = "提问内容不能为空")
    @Size(max = 500, message = "提问内容不能超过500个字符")
    @ApiModelProperty(value = "提问内容", required = true)
    private String question;

    /**
     * 会话标识（可选，用于多轮上下文扩展）
     */
    @ApiModelProperty(value = "会话标识")
    private String sessionId;

}
