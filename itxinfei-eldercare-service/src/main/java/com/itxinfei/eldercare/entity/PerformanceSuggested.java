package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 绩效考核实体（14.5.101 / FR-3.24.02）。
 * <p>
 * 口径（2026-11-25 拍板）：总分 = Σ(指标分×权重)，权重走
 * rule_config_suggested.hr.performance.weights；评级阈值走
 * hr.performance.grade.thresholds（默认 A≥90/B≥80/C≥70/D&lt;70，待 Q-201）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("绩效考核")
public class PerformanceSuggested extends BaseEntity {

    @ApiModelProperty("员工ID")
    private Long staffId;

    @ApiModelProperty("考核周期 yyyy-MM")
    private String period;

    @ApiModelProperty("总分 = Σ(指标分×权重)")
    private BigDecimal score;

    @ApiModelProperty("指标明细 JSON：[{code,name,score,weight}]")
    private String indicatorItems;

    @ApiModelProperty("评级 A/B/C/D")
    private String grade;

    @ApiModelProperty("状态：0草稿/1已确认")
    private String perfStatus;

    @ApiModelProperty("确认时间")
    private LocalDateTime confirmTime;

    // ---------- 查询条件（不落库） ----------

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;
}
