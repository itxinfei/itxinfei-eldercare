package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 能力评估列表项 VO（14.5 FR-3.30.01 / FR-3.30.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "能力评估列表项")
public class ElderAssessmentVo {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "评估单号")
    private String assessmentNo;

    @ApiModelProperty(value = "评估对象ID")
    private Long elderId;

    @ApiModelProperty(value = "评估对象姓名")
    private String elderName;

    @ApiModelProperty(value = "评估类型：1入院/2出院/3复评")
    private String assessmentType;

    @ApiModelProperty(value = "版本号")
    private Integer versionNo;

    @ApiModelProperty(value = "既有自定义总分（0–50）")
    private Integer totalScore;

    @ApiModelProperty(value = "护理等级名")
    private String careLevel;

    @ApiModelProperty(value = "状态：0草稿/1已提交/2已确认/3已复评")
    private String status;

    @ApiModelProperty(value = "国标适配编码（预留）")
    private String nationalCode;

    @ApiModelProperty(value = "评估结论")
    private String conclusion;

    @ApiModelProperty(value = "评估人ID")
    private Long assessorId;

    @ApiModelProperty(value = "评估人姓名")
    private String assessorName;

    @ApiModelProperty(value = "确认人姓名")
    private String confirmOperatorName;

    @ApiModelProperty(value = "确认时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime confirmTime;

    @ApiModelProperty(value = "复评周期（天）")
    private Integer reviewCycleDays;

    @ApiModelProperty(value = "下次复评日期")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate nextReviewDate;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @ApiModelProperty(value = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}
