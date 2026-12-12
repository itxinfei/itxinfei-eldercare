package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 能力评估保存入参（新增草稿 / 修改草稿共用，14.5 FR-3.30.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "能力评估保存入参")
public class ElderAssessmentSaveDto {

    @ApiModelProperty(value = "评估ID（修改草稿时必填，新增不传）")
    private Long id;

    @ApiModelProperty(value = "评估对象ID", required = true)
    private Long elderId;

    @ApiModelProperty(value = "评估类型：1入院/2出院/3复评", required = true)
    private String assessmentType;

    @ApiModelProperty(value = "既有自定义总分（0–50），提交时必填")
    private Integer totalScore;

    @ApiModelProperty(value = "评估结论 / 出院小结")
    private String conclusion;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "维度取值（草稿可缺，提交时按字典清单校验缺失）")
    private List<DimensionItem> dimensions;

    /**
     * 单个维度得分。
     */
    @Data
    @ApiModel(description = "维度得分")
    public static class DimensionItem {

        @ApiModelProperty(value = "维度编码（字典 assessment_dimension）", required = true)
        private String dimensionCode;

        @ApiModelProperty(value = "维度得分（默认域值 1–5，取配置）")
        private Integer score;
    }
}
