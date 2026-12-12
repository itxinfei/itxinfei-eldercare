package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 培训计划实体（14.5.101 / FR-3.24.02）。
 * <p>
 * 状态取字典 hr_training_status（PLAN 计划中 / FINISHED 已结束），为建议值待 Q-199。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("培训计划")
public class TrainingPlanSuggested extends BaseEntity {

    @ApiModelProperty("培训主题")
    private String title;

    @ApiModelProperty("开始日期")
    private LocalDate startDate;

    @ApiModelProperty("结束日期")
    private LocalDate endDate;

    @ApiModelProperty("讲师")
    private String teacher;

    @ApiModelProperty("状态：PLAN计划中/FINISHED已结束")
    private String status;

    // ---------- 查询条件（不落库） ----------

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;
}
