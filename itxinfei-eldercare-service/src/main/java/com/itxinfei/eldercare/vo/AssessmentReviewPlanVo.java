package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 复评计划列表项 VO（14.5 FR-3.30.02；逾期标记实时计算）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "复评计划")
public class AssessmentReviewPlanVo {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "评估对象ID")
    private Long elderId;

    @ApiModelProperty(value = "评估对象姓名")
    private String elderName;

    @ApiModelProperty(value = "来源评估ID")
    private Long assessmentId;

    @ApiModelProperty(value = "来源评估单号")
    private String assessmentNo;

    @ApiModelProperty(value = "应复评日期")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate dueDate;

    @ApiModelProperty(value = "状态：0待复评/1已完成/2已取消")
    private String status;

    @ApiModelProperty(value = "逾期标记：0未逾期/1逾期（实时计算）")
    private String overdueFlag;

    @ApiModelProperty(value = "是否已提醒责任人：0否/1是")
    private String notified;

    @ApiModelProperty(value = "实际完成时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime finishTime;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
