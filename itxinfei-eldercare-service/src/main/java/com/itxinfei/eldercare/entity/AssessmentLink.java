package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 评估结论联动建议（14.5 FR-3.30.03 / F11-1 建议表 assessment_link_suggested）。
 * <p>
 * 口径（2026-11-26 拍板）：
 * - 只读建议 + 状态留痕，不写入既有 NursingPlan（不替代 3.16）；
 * - 同一评估重算时旧记录 {@code activeFlag} 置 0 保留历史，不静默覆盖；
 * - 「已告知」只置状态位与授权校验结果，不真发消息（发送动作留后续）。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "评估结论联动建议")
public class AssessmentLink extends BaseEntity {

    @ApiModelProperty(value = "来源评估ID（elder_assessment_suggested.id）")
    private Long assessmentId;

    @ApiModelProperty(value = "评估对象（elder.id）")
    private Long elderId;

    @ApiModelProperty(value = "评估对象姓名（冗余展示，join elder）")
    private String elderName;

    @ApiModelProperty(value = "评估单号（冗余展示）")
    private String assessmentNo;

    @ApiModelProperty(value = "评估版本号快照")
    private Integer versionNo;

    @ApiModelProperty(value = "护理等级名快照")
    private String levelName;

    @ApiModelProperty(value = "评估总分快照（0–50）")
    private Integer totalScore;

    @ApiModelProperty(value = "护理计划建议项 JSON 数组串（[{item,freq}]）")
    private String planItems;

    @ApiModelProperty(value = "等级→巡查频次映射结果")
    private String patrolFreq;

    @ApiModelProperty(value = "状态：0待联动/1已建议/2已确认/3已告知")
    private String status;

    @ApiModelProperty(value = "确认人ID")
    private Long confirmOperatorId;

    @ApiModelProperty(value = "确认人姓名")
    private String confirmOperatorName;

    @ApiModelProperty(value = "确认时间")
    private LocalDateTime confirmTime;

    @ApiModelProperty(value = "告知授权校验状态：0未校验/1已授权/2未授权")
    private String consentStatus;

    @ApiModelProperty(value = "标记已告知操作人ID")
    private Long notifyOperatorId;

    @ApiModelProperty(value = "标记已告知操作人姓名")
    private String notifyOperatorName;

    @ApiModelProperty(value = "标记已告知时间")
    private LocalDateTime notifyTime;

    @ApiModelProperty(value = "当前有效版本：1有效/0历史")
    private String activeFlag;

    @ApiModelProperty(value = "逻辑删除：0正常/2删除")
    private String delFlag;
}
