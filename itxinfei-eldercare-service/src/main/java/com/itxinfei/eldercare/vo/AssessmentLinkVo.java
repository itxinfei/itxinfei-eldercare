package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评估结论联动建议展示（14.5 FR-3.30.03）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "评估结论联动建议")
public class AssessmentLinkVo {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "来源评估ID")
    private Long assessmentId;

    @ApiModelProperty(value = "评估对象ID")
    private Long elderId;

    @ApiModelProperty(value = "评估对象姓名")
    private String elderName;

    @ApiModelProperty(value = "评估单号")
    private String assessmentNo;

    @ApiModelProperty(value = "评估版本号快照")
    private Integer versionNo;

    @ApiModelProperty(value = "护理等级名快照")
    private String levelName;

    @ApiModelProperty(value = "评估总分快照")
    private Integer totalScore;

    @ApiModelProperty(value = "护理计划建议项 JSON 数组串（[{item,freq}]）")
    private String planItems;

    @ApiModelProperty(value = "等级→巡查频次映射结果")
    private String patrolFreq;

    @ApiModelProperty(value = "状态：0待联动/1已建议/2已确认/3已告知")
    private String status;

    @ApiModelProperty(value = "确认人姓名")
    private String confirmOperatorName;

    @ApiModelProperty(value = "确认时间")
    private LocalDateTime confirmTime;

    @ApiModelProperty(value = "告知授权校验状态：0未校验/1已授权/2未授权")
    private String consentStatus;

    @ApiModelProperty(value = "标记已告知操作人姓名")
    private String notifyOperatorName;

    @ApiModelProperty(value = "标记已告知时间")
    private LocalDateTime notifyTime;

    @ApiModelProperty(value = "当前有效版本：1有效/0历史")
    private String activeFlag;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createTime;
}
