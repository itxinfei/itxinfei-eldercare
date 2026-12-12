package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * BI 回答 VO（14.5 FR-3.26.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "BI 回答")
public class BiAnswerVo implements Serializable {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "会话ID")
    private Long sessionId;

    @ApiModelProperty(value = "指标域编码")
    private String metricCode;

    @ApiModelProperty(value = "指标域名称")
    private String metricName;

    @ApiModelProperty(value = "用户提问")
    private String question;

    @ApiModelProperty(value = "回答正文")
    private String answer;

    @ApiModelProperty(value = "回答来源")
    private String source;

    @ApiModelProperty(value = "模型标识")
    private String model;

    @ApiModelProperty(value = "是否流式")
    private String streamFlag;

    @ApiModelProperty(value = "耗时ms")
    private Long elapsedMs;

    @ApiModelProperty(value = "创建时间")
    private String createTime;
}
