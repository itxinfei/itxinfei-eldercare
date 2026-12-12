package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * BI 指标域展示 VO（14.5 FR-3.26.01；白名单内可用域）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "BI 指标域")
public class BiMetricVo implements Serializable {

    @ApiModelProperty(value = "指标域编码")
    private String code;

    @ApiModelProperty(value = "指标域名称")
    private String name;

    @ApiModelProperty(value = "可识别关键词（逗号分隔）")
    private String keywords;

    @ApiModelProperty(value = "示例问法")
    private String example;
}
