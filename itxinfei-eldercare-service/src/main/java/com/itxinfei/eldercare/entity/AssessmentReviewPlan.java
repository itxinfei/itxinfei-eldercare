package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 能力评估复评计划与逾期（14.5 FR-3.30.02）。
 * <p>
 * 确认评估时按复评周期生成；逾期优先按 due_date 实时计算，调度扫描仅兜底置 overdue_flag。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "复评计划")
public class AssessmentReviewPlan extends BaseEntity {

    @ApiModelProperty(value = "评估对象（elder.id）")
    private Long elderId;

    @ApiModelProperty(value = "评估对象姓名（冗余展示，分页 join elder）")
    private String elderName;

    @ApiModelProperty(value = "来源评估ID")
    private Long assessmentId;

    @ApiModelProperty(value = "来源评估单号（冗余展示）")
    private String assessmentNo;

    @ApiModelProperty(value = "应复评日期")
    private LocalDate dueDate;

    @ApiModelProperty(value = "状态：0待复评/1已完成/2已取消")
    private String status;

    @ApiModelProperty(value = "逾期标记：0未逾期/1逾期（实时计算 + 调度兜底）")
    private String overdueFlag;

    @ApiModelProperty(value = "是否已提醒责任人：0否/1是")
    private String notified;

    @ApiModelProperty(value = "实际完成时间")
    private LocalDateTime finishTime;

    @ApiModelProperty(value = "逻辑删除：0正常/2删除")
    private String delFlag;

    // ------- 以下为查询条件（不落库） -------
    @ApiModelProperty(value = "关键词：老人姓名")
    private String keyword;

    @ApiModelProperty(value = "是否只看逾期：1是")
    private String overdueOnly;

    @ApiModelProperty(value = "起始日期 yyyy-MM-dd")
    private String startDate;

    @ApiModelProperty(value = "结束日期 yyyy-MM-dd")
    private String endDate;
}
