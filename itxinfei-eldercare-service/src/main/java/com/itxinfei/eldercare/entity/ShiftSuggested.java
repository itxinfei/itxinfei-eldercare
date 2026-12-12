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
 * 员工排班实体（14.5.100 / FR-3.24.01）。
 * <p>
 * 口径（2026-11-25 拍板）：同一员工同一日期只能排一个班
 * （唯一键 uk_staff_date(staff_id, shift_date)）；班次取字典 hr_shift；
 * 状态 0 草稿 / 1 已发布 / 2 已撤回（建议值待 Q-197）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("员工排班")
public class ShiftSuggested extends BaseEntity {

    @ApiModelProperty("员工ID")
    private Long staffId;

    @ApiModelProperty("班次日期")
    private LocalDate shiftDate;

    @ApiModelProperty("班次（字典 hr_shift：DAY白班/NIGHT夜班）")
    private String shiftCode;

    @ApiModelProperty("部门（快照，便于按部门查看）")
    private String deptNo;

    @ApiModelProperty("状态：0草稿/1已发布/2已撤回")
    private String status;

    @ApiModelProperty("发布时间")
    private LocalDateTime publishTime;

    // ---------- 查询条件（不落库） ----------

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate shiftDateStart;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate shiftDateEnd;
}
