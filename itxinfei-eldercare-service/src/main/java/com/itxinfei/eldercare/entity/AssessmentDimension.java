package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 能力评估维度取值（14.5 FR-3.30.01）。
 * <p>
 * 维度清单来自字典 assessment_dimension，分值域取规则 assessment.dimensionScoreRange；
 * 国标编码仅预留字段，待 Q-234。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "能力评估维度取值")
public class AssessmentDimension extends BaseEntity {

    @ApiModelProperty(value = "评估主表ID")
    private Long assessmentId;

    @ApiModelProperty(value = "维度编码（字典 assessment_dimension）")
    private String dimensionCode;

    @ApiModelProperty(value = "维度名称")
    private String dimensionName;

    @ApiModelProperty(value = "维度得分")
    private Integer score;

    @ApiModelProperty(value = "国标维度编码（预留，待 Q-234）")
    private String nationalCode;
}
