package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * BI 回答记录实体（14.5 FR-3.26.01 对话式 BI）。
 * <p>
 * 口径：建议表 bi_answer_suggested（规划级，待 Q-202/Q-207 确认）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@ApiModel(description = "BI 回答记录")
public class BiAnswerSuggested extends BaseEntity {

    /** 会话ID（bi_session_suggested.id） */
    @ApiModelProperty(value = "会话ID")
    private Long sessionId;

    /** 命中的指标域编码（BiMetricRegistry 白名单） */
    @ApiModelProperty(value = "指标域编码")
    private String metricCode;

    /** 用户提问原文 */
    @ApiModelProperty(value = "用户提问")
    private String question;

    /** 回答正文（Markdown） */
    @ApiModelProperty(value = "回答正文")
    private String answer;

    /** 回答来源：检索片段/指标数据 JSON/模型名 */
    @ApiModelProperty(value = "回答来源")
    private String source;

    /** 模型标识（mock-template 或 dashscope 模型名） */
    @ApiModelProperty(value = "模型标识")
    private String model;

    /** 是否流式输出：1是/0否 */
    @ApiModelProperty(value = "是否流式")
    private String streamFlag;

    /** 端到端耗时（毫秒） */
    @ApiModelProperty(value = "耗时ms")
    private Long elapsedMs;
}
