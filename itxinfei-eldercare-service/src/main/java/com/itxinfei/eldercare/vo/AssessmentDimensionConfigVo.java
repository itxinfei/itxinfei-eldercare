package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 维度配置项 VO（FR-3.30.01 前端渲染用：维度清单来自字典，分值域来自规则）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "能力评估维度配置")
public class AssessmentDimensionConfigVo {

    @ApiModelProperty(value = "维度编码（字典 assessment_dimension）")
    private String dimensionCode;

    @ApiModelProperty(value = "维度名称")
    private String dimensionName;

    @ApiModelProperty(value = "最小分（规则 assessment.dimensionScoreRange）")
    private Integer minScore;

    @ApiModelProperty(value = "最大分（规则 assessment.dimensionScoreRange）")
    private Integer maxScore;

    @ApiModelProperty(value = "国标维度编码（预留，待 Q-234）")
    private String nationalCode;
}
