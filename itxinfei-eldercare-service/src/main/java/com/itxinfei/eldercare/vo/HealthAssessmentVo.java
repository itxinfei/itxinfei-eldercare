package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 健康评估记录 VO（14.5 FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "健康评估记录")
public class HealthAssessmentVo implements Serializable {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "评估单号")
    private String assessmentNo;

    @ApiModelProperty(value = "老人ID")
    private Long elderId;

    @ApiModelProperty(value = "老人姓名")
    private String elderName;

    @ApiModelProperty(value = "评估日期")
    private String assessmentDate;

    @ApiModelProperty(value = "量表模板")
    private String scaleCode;

    @ApiModelProperty(value = "量表名称")
    private String scaleName;

    @ApiModelProperty(value = "量表总分")
    private java.math.BigDecimal totalScore;

    @ApiModelProperty(value = "评估结论")
    private String conclusion;

    @ApiModelProperty(value = "量表作答明细JSON")
    private String items;

    @ApiModelProperty(value = "评估人")
    private Long assessorId;

    @ApiModelProperty(value = "评估人姓名")
    private String assessorName;

    @ApiModelProperty(value = "状态：0草稿/1已完成")
    private String status;

    @ApiModelProperty(value = "状态名称")
    private String statusName;

    @ApiModelProperty(value = "创建时间")
    private String createTime;
}
