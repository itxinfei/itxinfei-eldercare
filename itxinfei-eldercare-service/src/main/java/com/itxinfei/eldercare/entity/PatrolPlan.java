package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 分级巡查计划实体（14.5.123 / FR-3.30.06）。
 * <p>
 * 口径（2026-11-27 拍板 q1_a）：计划绑定老人（elder_id 必填）——GB 48013 巡查频次按老人失能等级定，
 * 不绑老人则「分级巡查」无法执行；同时关联当天同班次已发布排班（shift_id 可空，无排班仍生成）。
 * 状态机（F07-1）：0 待执行 / 1 已执行 / 2 逾期 / 3 已处理。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("分级巡查计划")
public class PatrolPlan extends BaseEntity {

    @ApiModelProperty("老人ID（elder.id）")
    private Long elderId;

    @ApiModelProperty("老人姓名快照")
    private String elderName;

    @ApiModelProperty("床位号快照")
    private String bedNumber;

    @ApiModelProperty("班次日期")
    private LocalDate shiftDate;

    @ApiModelProperty("班次（字典 hr_shift：DAY白班/NIGHT夜班）")
    private String shiftCode;

    @ApiModelProperty("关联已发布排班（shift_suggested.id，可空）")
    private Long shiftId;

    @ApiModelProperty("责任护理员（排班快照，可空则为护理管理员）")
    private String dutyStaffName;

    @ApiModelProperty("护理等级名快照（CareGrade.name）")
    private String levelName;

    @ApiModelProperty("计划巡查时点")
    private LocalDateTime patrolTime;

    @ApiModelProperty("巡查间隔小时（来自规则 assessment.levelPatrolFreq.intervalHours）")
    private Integer intervalHours;

    @ApiModelProperty("夜间20:00-06:00必查：0否/1是")
    private String nightRequired;

    @ApiModelProperty("状态：0待执行/1已执行/2逾期/3已处理")
    private String status;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;

    // ---------- 查询条件（不落库） ----------

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate shiftDateStart;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate shiftDateEnd;

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;
}
