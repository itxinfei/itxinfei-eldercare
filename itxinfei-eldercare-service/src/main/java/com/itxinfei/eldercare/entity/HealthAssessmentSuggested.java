package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 健康评估记录实体（14.5 FR-3.26.02 AI 健康报告的上游输入）。
 * <p>
 * 口径：建议表 health_assessment_suggested（规划级，待 Q-205 确认量表结构）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@ApiModel(description = "健康评估记录")
public class HealthAssessmentSuggested extends BaseEntity {

    /** 评估单号（系统生成） */
    @ApiModelProperty(value = "评估单号")
    private String assessmentNo;

    /** 评估对象（elder.id） */
    @ApiModelProperty(value = "老人ID")
    private Long elderId;

    /** 评估日期 */
    @ApiModelProperty(value = "评估日期")
    private LocalDate assessmentDate;

    /** 量表模板（字典 health_scale） */
    @ApiModelProperty(value = "量表模板")
    private String scaleCode;

    /** 量表总分（口径待确认） */
    @ApiModelProperty(value = "量表总分")
    private BigDecimal totalScore;

    /** 评估结论汇总（≤500字） */
    @ApiModelProperty(value = "评估结论")
    private String conclusion;

    /** 量表作答明细（JSON 字符串） */
    @ApiModelProperty(value = "量表作答明细JSON")
    private String items;

    /** 评估人（sys_user.id） */
    @ApiModelProperty(value = "评估人")
    private Long assessorId;

    /** 状态：0草稿/1已完成（字典 health_assessment_status） */
    @ApiModelProperty(value = "状态：0草稿/1已完成")
    private String status;

    /* ===== 以下为查询条件，不序列化给前端 ===== */

    /** 关键字（老人姓名 / 评估单号） */
    @JsonIgnore
    private String keyword;

    /** 评估状态（冗余于 status，便于 XML 条件命名清晰） */
    @JsonIgnore
    private String assessmentStatus;

    /** 起始评估日期 */
    @JsonIgnore
    private LocalDate startDate;

    /** 结束评估日期 */
    @JsonIgnore
    private LocalDate endDate;
}
