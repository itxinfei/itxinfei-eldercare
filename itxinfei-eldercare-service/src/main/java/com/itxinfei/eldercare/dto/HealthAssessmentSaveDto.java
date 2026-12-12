package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 健康评估记录保存请求（14.5 FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "健康评估记录保存请求")
public class HealthAssessmentSaveDto {

    /** 主键（编辑时必填） */
    @ApiModelProperty(value = "主键，编辑必填")
    private Long id;

    /** 老人ID */
    @ApiModelProperty(value = "老人ID", required = true)
    private Long elderId;

    /** 评估日期 yyyy-MM-dd */
    @ApiModelProperty(value = "评估日期", required = true)
    private String assessmentDate;

    /** 量表模板（字典 health_scale） */
    @ApiModelProperty(value = "量表模板")
    private String scaleCode;

    /** 量表总分 */
    @ApiModelProperty(value = "量表总分")
    private java.math.BigDecimal totalScore;

    /** 评估结论汇总 */
    @ApiModelProperty(value = "评估结论")
    private String conclusion;

    /** 量表作答明细 JSON */
    @ApiModelProperty(value = "量表作答明细JSON")
    private String items;

    /** 评估人 */
    @ApiModelProperty(value = "评估人")
    private Long assessorId;

    /** 状态：0草稿/1已完成 */
    @ApiModelProperty(value = "状态：0草稿/1已完成")
    private String status;
}
