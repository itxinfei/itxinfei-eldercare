package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 能力评估主表（14.5 FR-3.30.01 / FR-3.30.02）。
 * <p>
 * 版本号同老人同类型单调递增；历史版本只读，修改一律新建版本。
 * 既有 0–50 自定义总分口径保留（total_score + CareGrade 反算），
 * 结构化维度取值见 {@link AssessmentDimension}，国标映射待 Q-234（national_code 预留）。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "能力评估")
public class ElderAssessment extends BaseEntity {

    @ApiModelProperty(value = "评估单号")
    private String assessmentNo;

    @ApiModelProperty(value = "评估对象（elder.id）")
    private Long elderId;

    @ApiModelProperty(value = "评估对象姓名（冗余展示，分页 join elder）")
    private String elderName;

    @ApiModelProperty(value = "评估类型：1入院/2出院/3复评（字典 assessment_type）")
    private String assessmentType;

    @ApiModelProperty(value = "版本号：同老人同类型单调递增")
    private Integer versionNo;

    @ApiModelProperty(value = "既有自定义总分（0–50）")
    private Integer totalScore;

    @ApiModelProperty(value = "护理等级名（由 total_score 反算 CareGrade）")
    private String careLevel;

    @ApiModelProperty(value = "状态：0草稿/1已提交/2已确认/3已复评")
    private String status;

    @ApiModelProperty(value = "国标适配编码（预留，待 Q-234）")
    private String nationalCode;

    @ApiModelProperty(value = "评估结论 / 出院小结")
    private String conclusion;

    @ApiModelProperty(value = "评估人ID")
    private Long assessorId;

    @ApiModelProperty(value = "评估人姓名")
    private String assessorName;

    @ApiModelProperty(value = "确认人ID")
    private Long confirmOperatorId;

    @ApiModelProperty(value = "确认人姓名")
    private String confirmOperatorName;

    @ApiModelProperty(value = "确认时间")
    private LocalDateTime confirmTime;

    @ApiModelProperty(value = "复评周期（天，配置化）")
    private Integer reviewCycleDays;

    @ApiModelProperty(value = "下次复评日期")
    private LocalDate nextReviewDate;

    @ApiModelProperty(value = "逻辑删除：0正常/2删除")
    private String delFlag;

    // ------- 以下为查询条件（不落库） -------
    @ApiModelProperty(value = "关键词：老人姓名/评估单号")
    private String keyword;

    @ApiModelProperty(value = "起始日期 yyyy-MM-dd")
    private String startDate;

    @ApiModelProperty(value = "结束日期 yyyy-MM-dd")
    private String endDate;
}
