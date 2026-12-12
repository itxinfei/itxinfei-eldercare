package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * AI 健康报告 VO（14.5 FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "AI 健康报告")
public class HealthReportVo implements Serializable {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "报告编号")
    private String reportNo;

    @ApiModelProperty(value = "评估记录ID")
    private Long assessmentId;

    @ApiModelProperty(value = "评估单号")
    private String assessmentNo;

    @ApiModelProperty(value = "报告模板标识")
    private String templateId;

    @ApiModelProperty(value = "老人ID")
    private Long elderId;

    @ApiModelProperty(value = "老人姓名")
    private String elderName;

    @ApiModelProperty(value = "签署医生")
    private Long doctorId;

    @ApiModelProperty(value = "签署医生姓名")
    private String doctorName;

    @ApiModelProperty(value = "报告正文")
    private String content;

    @ApiModelProperty(value = "状态：0生成中/1待复核/2已签署/3生成失败")
    private String status;

    @ApiModelProperty(value = "状态名称")
    private String statusName;

    @ApiModelProperty(value = "版本号")
    private Integer version;

    @ApiModelProperty(value = "失败原因")
    private String failReason;

    @ApiModelProperty(value = "签署时间")
    private String signTime;

    @ApiModelProperty(value = "模型标识")
    private String model;

    @ApiModelProperty(value = "耗时ms")
    private Long elapsedMs;

    @ApiModelProperty(value = "创建时间")
    private String createTime;
}
