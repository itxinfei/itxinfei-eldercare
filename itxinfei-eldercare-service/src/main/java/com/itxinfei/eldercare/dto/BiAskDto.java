package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * BI 提问请求（14.5 FR-3.26.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "BI 提问请求")
public class BiAskDto {

    /** 会话ID；为空则自动新建会话（sessionId=null） */
    @ApiModelProperty(value = "会话ID，可空")
    private Long sessionId;

    /** 用户问题（≤500字） */
    @NotBlank(message = "请输入你的问题")
    @ApiModelProperty(value = "用户问题", required = true)
    private String question;

    /** 是否流式输出：1是/0否（默认 1，SSE） */
    @ApiModelProperty(value = "是否流式：1是/0否")
    private Integer stream = 1;
}
