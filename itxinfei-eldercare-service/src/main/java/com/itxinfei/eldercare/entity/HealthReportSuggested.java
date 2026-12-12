package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * AI 健康报告实体（14.5 FR-3.26.02）。
 * <p>
 * 口径：建议表 health_report_suggested（规划级，待 Q-207 确认）。
 * 须人工复核后签署生效；不自动修改护理计划。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@ApiModel(description = "AI 健康报告")
public class HealthReportSuggested extends BaseEntity {

    /** 报告编号（系统生成） */
    @ApiModelProperty(value = "报告编号")
    private String reportNo;

    /** 评估记录ID（health_assessment_suggested.id，须已完成） */
    @ApiModelProperty(value = "评估记录ID")
    private Long assessmentId;

    /** 报告模板标识（默认取自规则中心 health.report.template.default） */
    @ApiModelProperty(value = "报告模板标识")
    private String templateId;

    /** 老人ID（冗余，便于按老人查询） */
    @ApiModelProperty(value = "老人ID")
    private Long elderId;

    /** 签署医生（sys_user.id） */
    @ApiModelProperty(value = "签署医生")
    private Long doctorId;

    /** 报告正文（Markdown） */
    @ApiModelProperty(value = "报告正文")
    private String content;

    /** 状态：0生成中/1待复核/2已签署/3生成失败（字典 health_report_status） */
    @ApiModelProperty(value = "状态：0生成中/1待复核/2已签署/3生成失败")
    private String status;

    /** 版本号（重新生成+1） */
    @ApiModelProperty(value = "版本号")
    private Integer version;

    /** 生成失败原因（双期留存） */
    @ApiModelProperty(value = "失败原因")
    private String failReason;

    /** 签署时间 */
    @ApiModelProperty(value = "签署时间")
    private LocalDateTime signTime;

    /** 模型/生成方式标识 */
    @ApiModelProperty(value = "模型标识")
    private String model;

    /** 实际使用的 prompt 模板ID */
    @ApiModelProperty(value = "prompt模板ID")
    private String promptTemplateId;

    /** 生成耗时（毫秒） */
    @ApiModelProperty(value = "耗时ms")
    private Long elapsedMs;

    /* ===== 以下为查询条件，不序列化给前端 ===== */

    /** 关键字（报告编号 / 老人姓名） */
    @JsonIgnore
    private String keyword;

    /** 报告状态（冗余于 status） */
    @JsonIgnore
    private String reportStatus;

    /** 起始创建时间 */
    @JsonIgnore
    private LocalDateTime startTime;

    /** 结束创建时间 */
    @JsonIgnore
    private LocalDateTime endTime;
}
